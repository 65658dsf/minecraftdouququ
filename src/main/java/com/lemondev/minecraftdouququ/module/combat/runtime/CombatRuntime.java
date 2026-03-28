package com.lemondev.minecraftdouququ.module.combat.runtime;

import com.lemondev.minecraftdouququ.module.combat.attribute.DamageTakenAmplifier;
import com.lemondev.minecraftdouququ.module.combat.attribute.AttackPower;
import com.lemondev.minecraftdouququ.module.combat.attribute.EquipmentAttributeNeutralizer;
import com.lemondev.minecraftdouququ.module.combat.config.MobGrowthConfigService;
import com.lemondev.minecraftdouququ.module.combat.data.CombatDataStore;
import com.lemondev.minecraftdouququ.module.combat.data.MobCombatState;
import com.lemondev.minecraftdouququ.module.combat.data.PlayerCombatData;
import com.lemondev.minecraftdouququ.module.combat.faction.Faction;
import com.lemondev.minecraftdouququ.module.combat.item.CombatItems;
import com.lemondev.minecraftdouququ.module.combat.network.CombatNetworking;
import com.lemondev.minecraftdouququ.module.combat.skill.SkillRegistry;
import com.lemondev.minecraftdouququ.module.combat.skill.skills.chbs;
import com.lemondev.minecraftdouququ.module.combat.skill.skills.jsph;
import com.lemondev.minecraftdouququ.module.combat.skill.skills.xdwz;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.summon_tracker;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@SuppressWarnings("null")
public final class CombatRuntime {
    private static final String DRAW_RESULT_ID = "draw";
    private static final double DUEL_TARGET_RANGE = 20.0D;
    private static final double DUEL_MELEE_RANGE = 2.6D;
    private static final double DUEL_MOVE_MULTIPLIER = 2.0D;
    private static final int DAMAGE_TEXT_LIFETIME_TICKS = 50;
    private static final int DAMAGE_TEXT_MAX_LIFETIME_TICKS = 50;
    private static final long DAMAGE_TEXT_MERGE_WINDOW_TICKS = 8L;
    private static final long KILL_CREDIT_EXPIRE_TICKS = 200L;
    private static final String DAMAGE_TEXT_ENTITY_TAG = "minecraftdouququ_damage_float";
    private static final CombatRuntime INSTANCE = new CombatRuntime();

    private final CombatDataStore dataStore = new CombatDataStore();
    private final MobGrowthConfigService growthConfigService = MobGrowthConfigService.get();
    private final SkillRegistry skillRegistry = SkillRegistry.get();
    private final Map<UUID, DamageTextInfo> damageTexts = new HashMap<>();
    private final Map<UUID, Float> healthSnapshot = new HashMap<>();
    private final Map<UUID, Deque<Float>> pendingDamageHealth = new HashMap<>();
    private final Map<UUID, KillCredit> pendingKillCredits = new HashMap<>();
    private String lastWinnerFactionId;
    private boolean duelStarted;
    private int previousRedAlive;
    private int previousBlueAlive;
    private int skillDamageContextDepth;
    private DuelStats duelStats = new DuelStats();
    private long duelStartTick;

    private CombatRuntime() {
    }

    public static CombatRuntime get() {
        return INSTANCE;
    }

    public void initialize() {
        CombatItems.initialize();
        CombatNetworking.registerServer();
        skillRegistry.initialize();
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            dataStore.init(server);
            growthConfigService.initialize();
            refreshFactionEntities(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> dataStore.saveIfDirty());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tickHealTexts(server, server.getTicks());
            tickDamageTexts(server, server.getTicks());
            refreshFactionEquipmentBonuses(server);
            if (server.getTicks() % 20 == 0) {
                cleanupTaggedDamageTexts(server);
            }
            driveFactionDuel(server);
            if (server.getTicks() % 200 == 0) {
                dataStore.saveIfDirty();
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            PlayerCombatData data = dataStore.getOrCreate(handler.player.getUuid());
            CombatNetworking.syncPlayerData(handler.player, data);
        });
        UseItemCallback.EVENT.register(this::onUseItem);
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> onRightClickEntity(player, world, hand, entity));
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> onLeftClickBlock(player, world, hand));
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> onLeftClickEntity(player, world, hand, entity));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(this::allowDamage);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(this::afterDamage);
    }

    private boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        String targetFaction = dataStore.getEntityFaction(entity.getUuid()).orElse(null);
        if (targetFaction != null && shouldIgnoreFactionEnvironmentalDamage(source)) {
            return false;
        }
        Entity attacker = source.getAttacker();
        if (!(attacker instanceof LivingEntity livingAttacker)) {
            pushHealthBeforeDamage(entity);
            return true;
        }
        if (livingAttacker == entity) {
            pushHealthBeforeDamage(entity);
            return true;
        }
        String attackerFaction = dataStore.getEntityFaction(livingAttacker.getUuid()).orElse(null);
        if (attackerFaction == null) {
            pushHealthBeforeDamage(entity);
            return true;
        }
        if (targetFaction == null) {
            pushHealthBeforeDamage(entity);
            return true;
        }
        boolean allowed = !attackerFaction.equals(targetFaction);
        if (allowed) {
            pushHealthBeforeDamage(entity);
        }
        return allowed;
    }

    private void afterDamage(LivingEntity entity, DamageSource source, float baseDamageTaken, float damageTaken, boolean blocked) {
        float actualDamage = consumeActualDamage(entity, damageTaken);
        if (actualDamage <= 0.01F) {
            return;
        }
        MinecraftServer server = entity.getEntityWorld().getServer();
        if (server == null) {
            return;
        }
        recordDamageEvent(entity, actualDamage, source, server.getTicks());
        spawnDamageText(entity, actualDamage, server.getTicks(), detectDamageTextType(source));
        processDeferredKill(server, entity, source, server.getTicks());
    }

    private void pushHealthBeforeDamage(LivingEntity entity) {
        pendingDamageHealth.computeIfAbsent(entity.getUuid(), ignored -> new ArrayDeque<>()).addLast(entity.getHealth());
    }

    private float consumeActualDamage(LivingEntity entity, float fallback) {
        Deque<Float> snapshots = pendingDamageHealth.get(entity.getUuid());
        if (snapshots == null || snapshots.isEmpty()) {
            return fallback;
        }
        float before = snapshots.removeLast();
        if (snapshots.isEmpty()) {
            pendingDamageHealth.remove(entity.getUuid());
        }
        return Math.max(0.0F, before - entity.getHealth());
    }

    private void spawnDamageText(LivingEntity target, float amount, long currentTick, DamageTextType type) {
        if (!(target.getEntityWorld() instanceof ServerWorld world)) {
            return;
        }
        DamageTextInfo old = damageTexts.get(target.getUuid());
        if (old != null && old.type() == type && currentTick - old.lastUpdateTick() <= DAMAGE_TEXT_MERGE_WINDOW_TICKS) {
            Entity oldEntity = world.getEntity(old.standUuid());
            if (oldEntity instanceof ArmorStandEntity stand) {
                float mergedAmount = old.amount() + amount;
                stand.setCustomName(Text.literal(formatDamageText(mergedAmount, type)).formatted(colorFor(mergedAmount, type, target)));
                stand.refreshPositionAndAngles(target.getX(), target.getBodyY(0.95D), target.getZ(), stand.getYaw(), stand.getPitch());
                long expireTick = Math.min(currentTick + DAMAGE_TEXT_LIFETIME_TICKS, old.hardExpireTick());
                damageTexts.put(target.getUuid(), new DamageTextInfo(target.getUuid(), stand.getUuid(), expireTick, old.hardExpireTick(), mergedAmount, type, currentTick));
                return;
            }
        }
        if (old != null) {
            Entity oldEntity = world.getEntity(old.standUuid());
            if (oldEntity instanceof ArmorStandEntity oldStand) {
                oldStand.discard();
            }
        }
        ArmorStandEntity stand = new ArmorStandEntity(world, target.getX(), target.getBodyY(0.85D), target.getZ());
        stand.setInvisible(true);
        stand.setNoGravity(true);
        stand.setSilent(true);
        stand.setInvulnerable(true);
        stand.addCommandTag(DAMAGE_TEXT_ENTITY_TAG);
        stand.setCustomName(Text.literal(formatDamageText(amount, type)).formatted(colorFor(amount, type, target)));
        stand.setCustomNameVisible(true);
        world.spawnEntity(stand);
        long hardExpireTick = currentTick + DAMAGE_TEXT_MAX_LIFETIME_TICKS;
        long expireTick = Math.min(currentTick + DAMAGE_TEXT_LIFETIME_TICKS, hardExpireTick);
        damageTexts.put(target.getUuid(), new DamageTextInfo(target.getUuid(), stand.getUuid(), expireTick, hardExpireTick, amount, type, currentTick));
    }

    private void tickHealTexts(MinecraftServer server, long currentTick) {
        for (UUID uuid : dataStore.allEntityFactions().keySet()) {
            Entity entity = findEntity(server, uuid);
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
                healthSnapshot.remove(uuid);
                continue;
            }
            float now = living.getHealth();
            Float before = healthSnapshot.put(uuid, now);
            if (before == null) {
                continue;
            }
            float healed = now - before;
            if (healed > 0.05F) {
                recordHealEvent(living, healed);
                spawnDamageText(living, healed, currentTick, DamageTextType.HEAL);
            }
        }
    }

    private void tickDamageTexts(MinecraftServer server, long currentTick) {
        for (var iterator = damageTexts.entrySet().iterator(); iterator.hasNext(); ) {
            var entry = iterator.next();
            DamageTextInfo info = entry.getValue();
            Entity entity = findEntity(server, info.standUuid());
            if (!(entity instanceof ArmorStandEntity stand)) {
                iterator.remove();
                continue;
            }
            if (currentTick > info.expireTick()) {
                stand.discard();
                iterator.remove();
                continue;
            }
            stand.refreshPositionAndAngles(stand.getX(), stand.getY() + 0.03D, stand.getZ(), stand.getYaw(), stand.getPitch());
        }
    }

    private void cleanupTaggedDamageTexts(MinecraftServer server) {
        Set<UUID> trackedStands = new HashSet<>();
        for (DamageTextInfo info : damageTexts.values()) {
            trackedStands.add(info.standUuid());
        }
        for (ServerWorld world : server.getWorlds()) {
            for (Entity entity : world.iterateEntities()) {
                if (!(entity instanceof ArmorStandEntity stand)) {
                    continue;
                }
                if (!stand.getCommandTags().contains(DAMAGE_TEXT_ENTITY_TAG)) {
                    continue;
                }
                if (trackedStands.contains(stand.getUuid())) {
                    continue;
                }
                stand.discard();
            }
        }
    }

    private String formatDamageText(float amount, DamageTextType type) {
        return String.format(Locale.ROOT, "%s%.1f", type == DamageTextType.HEAL ? "+" : "-", amount);
    }

    private Formatting colorFor(float amount, DamageTextType type, LivingEntity target) {
        if (type == DamageTextType.HEAL) {
            return Formatting.GREEN;
        }
        if (type == DamageTextType.POISON) {
            return Formatting.DARK_GREEN;
        }
        if (type == DamageTextType.REFLECT) {
            return Formatting.GRAY;
        }
        if (amount >= Math.max(12.0F, target.getMaxHealth() * 0.18F)) {
            return Formatting.GOLD;
        }
        return Formatting.RED;
    }

    private DamageTextType detectDamageTextType(DamageSource source) {
        if (source != null) {
            String name = source.getName();
            if (name != null) {
                String lower = name.toLowerCase(Locale.ROOT);
                if (lower.contains("thorns") || lower.contains("reflect")) {
                    return DamageTextType.REFLECT;
                }
            }
            if (source.getAttacker() == null && "magic".equals(source.getName())) {
                return DamageTextType.POISON;
            }
        }
        return DamageTextType.DAMAGE;
    }

    private ActionResult onUseItem(PlayerEntity player, net.minecraft.world.World world, Hand hand) {
        if (world.isClient()) {
            return ActionResult.PASS;
        }
        if (!isFactionBadge(player.getStackInHand(hand))) {
            return ActionResult.PASS;
        }
        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
        if (player.isSneaking()) {
            clearAllFactions(serverPlayer);
            return ActionResult.SUCCESS;
        }
        serverPlayer.sendMessage(Text.literal("左键标记红方，右键标记蓝方；Shift+左键开始战斗；Shift+右键清除全部阵营").formatted(Formatting.YELLOW), true);
        return ActionResult.SUCCESS;
    }

    private ActionResult onRightClickEntity(PlayerEntity player, net.minecraft.world.World world, Hand hand, Entity entity) {
        if (world.isClient()) {
            return ActionResult.PASS;
        }
        if (!isFactionBadge(player.getStackInHand(hand))) {
            return ActionResult.PASS;
        }
        if (player.isSneaking()) {
            return ActionResult.PASS;
        }
        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
        markEntityFaction(serverPlayer, entity, Faction.BLUE);
        return ActionResult.SUCCESS;
    }

    private ActionResult onLeftClickEntity(PlayerEntity player, net.minecraft.world.World world, Hand hand, Entity entity) {
        if (world.isClient()) {
            return ActionResult.PASS;
        }
        if (!isFactionBadge(player.getStackInHand(hand))) {
            return ActionResult.PASS;
        }
        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
        markEntityFaction(serverPlayer, entity, Faction.RED);
        return ActionResult.SUCCESS;
    }

    private ActionResult onLeftClickBlock(PlayerEntity player, net.minecraft.world.World world, Hand hand) {
        if (world.isClient()) {
            return ActionResult.PASS;
        }
        if (!isFactionBadge(player.getStackInHand(hand))) {
            return ActionResult.PASS;
        }
        if (!player.isSneaking()) {
            return ActionResult.PASS;
        }
        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
        startDuel(serverPlayer);
        return ActionResult.SUCCESS;
    }

    public void startDuel(ServerPlayerEntity starter) {
        MinecraftServer server = ((ServerWorld) starter.getEntityWorld()).getServer();
        DuelControlResult result = startDuelInternal(server);
        Formatting formatting = result.success() ? Formatting.GREEN : Formatting.RED;
        starter.sendMessage(Text.literal(result.message()).formatted(formatting), true);
    }

    public DuelControlResult startDuel(MinecraftServer server) {
        return startDuelInternal(server);
    }

    private DuelControlResult startDuelInternal(MinecraftServer server) {
        if (duelStarted) {
            return new DuelControlResult(false, "当前阵营决斗已在进行中");
        }
        growthConfigService.initialize();
        refreshFactionEntities(server);
        DuelSnapshot snapshot = duelSnapshot(server);
        if (snapshot.redAlive() == 0 && snapshot.blueAlive() == 0) {
            return new DuelControlResult(false, "当前没有已标记阵营的生物");
        }
        if (snapshot.redAlive() == 0 || snapshot.blueAlive() == 0) {
            return new DuelControlResult(false, "必须先同时存在红方与蓝方生物，才能开始战斗");
        }
        applyFactionMobAi(server, true);
        duelStarted = true;
        duelStats = new DuelStats();
        duelStartTick = server.getTicks();
        lastWinnerFactionId = null;
        previousRedAlive = snapshot.redAlive();
        previousBlueAlive = snapshot.blueAlive();
        pendingKillCredits.clear();
        return new DuelControlResult(true, "阵营战斗已开始");
    }

    public DuelControlResult stopDuel(MinecraftServer server) {
        if (!duelStarted) {
            return new DuelControlResult(false, "当前没有进行中的阵营决斗");
        }
        stopDuelInternal(server);
        return new DuelControlResult(true, "已停止阵营决斗");
    }

    private void markEntityFaction(ServerPlayerEntity operator, Entity entity, Faction faction) {
        if (!(entity instanceof LivingEntity livingEntity)) {
            operator.sendMessage(Text.literal("仅可为生物设置阵营").formatted(Formatting.RED), true);
            return;
        }
        growthConfigService.initialize();
        dataStore.setEntityFaction(entity.getUuid(), faction.id());
        MobCombatState state = dataStore.getOrCreateEntityState(entity.getUuid());
        state.setStar(growthConfigService.clampStar(livingEntity, state.star()));
        growthConfigService.applyGrowthStats(livingEntity, state.star());
        restoreEntityStateOnFactionAssign(livingEntity);
        dataStore.markDirty();
        applyFactionVisual(livingEntity, faction);
        setEntityAiEnabled(livingEntity, false);
        Text message = Text.literal("已标记" + livingEntity.getType().getName().getString() + " 为 " + faction.displayName()).formatted(faction.color());
        operator.sendMessage(message, true);
    }

    private void applyFactionVisual(LivingEntity entity, Faction faction) {
        float currentHealth = Math.max(0.0F, entity.getHealth());
        float maxHealth = Math.max(currentHealth, entity.getMaxHealth());
        String healthText = String.format(Locale.ROOT, "%.1f/%.1f", currentHealth, maxHealth);
        int star = dataStore.getEntityState(entity.getUuid()).map(MobCombatState::star).orElse(1);
        int killCount = dataStore.getEntityState(entity.getUuid()).map(MobCombatState::starKillCount).orElse(0);
        double power = growthConfigService.computeCombatPower(entity, star);
        if (!summon_tracker.isTracked(entity.getUuid())) {
            String display = entity.getType().getName().getString()
                    + " [" + healthText + "]"
                    + " ☆" + star
                    + " K" + killCount
                    + " P" + String.format(Locale.ROOT, "%.0f", power);
            entity.setCustomName(Text.literal(display).formatted(faction.color()));
            entity.setCustomNameVisible(true);
        }
        if (entity.getEntityWorld() instanceof ServerWorld serverWorld) {
            double indicatorX = entity.getX();
            double indicatorY = entity.getY() + entity.getHeight() + 0.28D;
            double indicatorZ = entity.getZ();
            if (faction == Faction.RED) {
                serverWorld.spawnParticles(ParticleTypes.FLAME, indicatorX, indicatorY, indicatorZ, 1, 0.0D, 0.0D, 0.0D, 0.0D);
                return;
            }
            serverWorld.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, indicatorX, indicatorY, indicatorZ, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private void clearAllFactions(ServerPlayerEntity operator) {
        int cleared = 0;
        for (UUID entityUuid : dataStore.allEntityFactions().keySet()) {
            Entity entity = findEntity(((ServerWorld) operator.getEntityWorld()).getServer(), entityUuid);
            if (entity instanceof LivingEntity living) {
                clearFactionVisual(living);
                setEntityAiEnabled(living, true);
                cleared++;
            }
        }
        dataStore.clearEntityFactions();
        duelStarted = false;
        duelStats = new DuelStats();
        duelStartTick = 0L;
        lastWinnerFactionId = null;
        previousRedAlive = 0;
        previousBlueAlive = 0;
        operator.sendMessage(Text.literal("已清除全部阵营标记，数量: " + cleared).formatted(Formatting.GRAY), true);
    }

    private void clearFactionVisual(LivingEntity entity) {
        entity.setCustomName(null);
        entity.setCustomNameVisible(false);
        if (entity.getEntityWorld() instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(ParticleTypes.CLOUD, entity.getX(), entity.getBodyY(0.5D), entity.getZ(), 10, 0.2D, 0.2D, 0.2D, 0.02D);
        }
    }

    private void driveFactionDuel(MinecraftServer server) {
        skillRegistry.tickGlobal(server);
        tickFactionEnvironmentalProtection(server);
        if (!duelStarted) {
            return;
        }
        Map<UUID, String> factionMap = dataStore.allEntityFactions();
        if (factionMap.isEmpty()) {
            duelStarted = false;
            return;
        }
        Map<UUID, FactionEntity> active = new HashMap<>();
        List<UUID> stale = new ArrayList<>();
        for (Map.Entry<UUID, String> entry : factionMap.entrySet()) {
            Faction faction = Faction.fromId(entry.getValue());
            Entity entity = findEntity(server, entry.getKey());
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
                stale.add(entry.getKey());
                continue;
            }
            active.put(entry.getKey(), new FactionEntity(living, faction));
        }
        for (UUID uuid : stale) {
            dataStore.removeEntityFaction(uuid);
        }
        for (FactionEntity entry : active.values()) {
            clearFriendlyAggro(entry.entity());
            applyFactionVisual(entry.entity(), entry.faction());
            List<LivingEntity> nearbyAllies = collectNearbyAllies(entry.entity(), entry.faction(), active.values());
            List<LivingEntity> nearbyEnemies = collectNearbyEnemies(entry.entity(), entry.faction(), active.values());
            List<LivingEntity> skillKillWatch = new ArrayList<>();
            for (LivingEntity enemy : nearbyEnemies) {
                if (enemy.isAlive()) {
                    skillKillWatch.add(enemy);
                }
            }
            runWithSkillDamageContext(() -> skillRegistry.tickAutoSkills(server, entry.entity(), entry.faction(), nearbyAllies, nearbyEnemies));
            for (LivingEntity enemy : skillKillWatch) {
                if (!enemy.isAlive()) {
                    onEntityKill(server, entry.entity(), enemy);
                }
            }
            if (jsph.isShoulderBound(entry.entity())) {
                clearCombatTarget(entry.entity());
                continue;
            }
            LivingEntity enemy = findNearestEnemy(entry.entity(), entry.faction(), active.values());
            if (enemy == null) {
                clearCombatTarget(entry.entity());
                continue;
            }
            if (isFeared(entry.entity())) {
                fleeFromEnemy(entry.entity(), enemy);
                continue;
            }
            if (entry.entity() instanceof MobEntity mobEntity) {
                mobEntity.setTarget(enemy);
            }
            pursueEnemy(entry.entity(), enemy);
            int attackIntervalTicks = attackIntervalTicks(entry.entity(), server.getTicks());
            if (entry.entity().squaredDistanceTo(enemy) <= DUEL_MELEE_RANGE * DUEL_MELEE_RANGE && server.getTicks() % attackIntervalTicks == 0) {
                int star = Math.max(1, getEntityStar(entry.entity().getUuid()));
                float attackDamage = (float) AttackPower.read(entry.entity(), growthConfigService.resolveAttackFallback(entry.entity(), star));
                float finalDamage = (attackDamage > 0 ? attackDamage : 1.0F) * star;
                finalDamage = xdwz.consumeStealthAttackBonus(entry.entity(), server.getTicks(), finalDamage);
                double critChance = skillRegistry.critChanceBuffPercent(entry.entity(), server.getTicks());
                if (entry.entity().getRandom().nextDouble() < Math.max(0.0D, Math.min(1.0D, critChance))) {
                    double critDamageBonus = skillRegistry.critDamageBuffPercent(entry.entity(), server.getTicks());
                    double critMultiplier = Math.max(1.0D, 1.5D + critDamageBonus);
                    finalDamage = (float) (finalDamage * critMultiplier);
                }
                finalDamage = chbs.applyDamageReduction(enemy, finalDamage, server.getTicks());
                finalDamage = DamageTakenAmplifier.apply(enemy, finalDamage, server.getTicks(), 1.2D);
                if (enemy.getEntityWorld() instanceof ServerWorld enemyWorld) {
                    Faction enemyFaction = active.get(enemy.getUuid()) != null ? active.get(enemy.getUuid()).faction() : entry.faction();
                    List<LivingEntity> enemyAllies = collectNearbyAllies(enemy, enemyFaction, active.values());
                    jsph.onHostDamaged(enemy, server.getTicks());
                    boolean attackerAliveBefore = entry.entity().isAlive();
                    if (skillRegistry.beforePhysicalDamage(server, enemy, entry.entity(), finalDamage, enemyAllies)) {
                        if (attackerAliveBefore && !entry.entity().isAlive()) {
                            onEntityKill(server, enemy, entry.entity());
                        }
                        continue;
                    }
                    boolean wasAlive = enemy.isAlive();
                    enemy.damage(enemyWorld, entry.entity().getDamageSources().mobAttack(entry.entity()), finalDamage);
                    if (wasAlive && !enemy.isAlive()) {
                        onEntityKill(server, entry.entity(), enemy);
                    }
                }
            }
        }
        int redAlive = 0;
        int blueAlive = 0;
        for (FactionEntity entry : active.values()) {
            if (!entry.entity().isAlive()) {
                continue;
            }
            if (entry.faction() == Faction.RED) {
                redAlive++;
            } else if (entry.faction() == Faction.BLUE) {
                blueAlive++;
            }
        }
        if (redAlive == 0 && blueAlive == 0) {
            if (previousRedAlive > 0 && previousBlueAlive > 0 && !DRAW_RESULT_ID.equals(lastWinnerFactionId)) {
                duelStarted = false;
                lastWinnerFactionId = DRAW_RESULT_ID;
                applyFactionMobAi(server, false);
                server.getPlayerManager().broadcast(Text.literal("阵营决斗结束，结果：平局").formatted(Formatting.GRAY), false);
                broadcastDuelStats(server, "平局");
            } else {
                duelStarted = false;
                lastWinnerFactionId = null;
                applyFactionMobAi(server, false);
            }
            previousRedAlive = 0;
            previousBlueAlive = 0;
            return;
        }
        previousRedAlive = redAlive;
        previousBlueAlive = blueAlive;
        announceWinner(server, redAlive, blueAlive);
    }

    private LivingEntity findNearestEnemy(LivingEntity source, Faction sourceFaction, Iterable<FactionEntity> entries) {
        LivingEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (FactionEntity entry : entries) {
            if (entry.entity() == source || entry.faction() == sourceFaction) {
                continue;
            }
            if (entry.entity().getEntityWorld() != source.getEntityWorld()) {
                continue;
            }
            if (xdwz.isUntargetableForStealth(entry.entity(), source.getEntityWorld().getServer().getTicks())) {
                continue;
            }
            double distance = source.squaredDistanceTo(entry.entity());
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = entry.entity();
            }
        }
        return nearest;
    }

    private List<LivingEntity> collectNearbyAllies(LivingEntity source, Faction sourceFaction, Iterable<FactionEntity> entries) {
        List<LivingEntity> allies = new ArrayList<>();
        allies.add(source);
        for (FactionEntity entry : entries) {
            if (entry.faction() != sourceFaction || entry.entity() == source) {
                continue;
            }
            if (entry.entity().getEntityWorld() != source.getEntityWorld()) {
                continue;
            }
            if (source.squaredDistanceTo(entry.entity()) > DUEL_TARGET_RANGE * DUEL_TARGET_RANGE) {
                continue;
            }
            allies.add(entry.entity());
        }
        return allies;
    }

    private List<LivingEntity> collectNearbyEnemies(LivingEntity source, Faction sourceFaction, Iterable<FactionEntity> entries) {
        List<LivingEntity> enemies = new ArrayList<>();
        for (FactionEntity entry : entries) {
            if (entry.faction() == sourceFaction || entry.entity() == source) {
                continue;
            }
            if (entry.entity().getEntityWorld() != source.getEntityWorld()) {
                continue;
            }
            if (source.squaredDistanceTo(entry.entity()) > DUEL_TARGET_RANGE * DUEL_TARGET_RANGE) {
                continue;
            }
            if (xdwz.isUntargetableForStealth(entry.entity(), source.getEntityWorld().getServer().getTicks())) {
                continue;
            }
            enemies.add(entry.entity());
        }
        return enemies;
    }

    private void clearFriendlyAggro(LivingEntity source) {
        if (!(source instanceof MobEntity mobEntity)) {
            return;
        }
        LivingEntity target = mobEntity.getTarget();
        if (target == null) {
            return;
        }
        String sourceFaction = dataStore.getEntityFaction(source.getUuid()).orElse(null);
        String targetFaction = dataStore.getEntityFaction(target.getUuid()).orElse(null);
        if (sourceFaction == null || targetFaction == null) {
            return;
        }
        if (!sourceFaction.equals(targetFaction)) {
            return;
        }
        clearCombatTarget(source);
    }

    private void clearCombatTarget(LivingEntity source) {
        if (!(source instanceof MobEntity mobEntity)) {
            return;
        }
        mobEntity.setTarget(null);
        mobEntity.getNavigation().stop();
    }

    private void pursueEnemy(LivingEntity source, LivingEntity enemy) {
        if (source.getEntityWorld() != enemy.getEntityWorld()) {
            return;
        }
        double distanceSquared = source.squaredDistanceTo(enemy);
        if (distanceSquared <= DUEL_MELEE_RANGE * DUEL_MELEE_RANGE) {
            return;
        }
        if (source instanceof MobEntity mobEntity) {
            double moveSpeed = safeAttribute(source, EntityAttributes.MOVEMENT_SPEED, 0.25D);
            double navigationSpeed = moveSpeed > 0.0D ? Math.max(0.8D, Math.min(1.8D, moveSpeed * 2.2D)) : 1.0D;
            navigationSpeed *= DUEL_MOVE_MULTIPLIER;
            mobEntity.getNavigation().startMovingTo(enemy, navigationSpeed);
            return;
        }
        Vec3d offset = new Vec3d(enemy.getX() - source.getX(), enemy.getY() - source.getY(), enemy.getZ() - source.getZ());
        Vec3d direction = offset.lengthSquared() > 1.0E-6D ? offset.normalize() : Vec3d.ZERO;
        source.setVelocity(source.getVelocity().multiply(0.6D).add(direction.multiply(0.12D * DUEL_MOVE_MULTIPLIER)));
    }

    private boolean isFeared(LivingEntity entity) {
        StatusEffectInstance slowness = entity.getStatusEffect(StatusEffects.SLOWNESS);
        StatusEffectInstance weakness = entity.getStatusEffect(StatusEffects.WEAKNESS);
        return slowness != null && slowness.getAmplifier() >= 10
                && weakness != null && weakness.getAmplifier() >= 2;
    }

    private void fleeFromEnemy(LivingEntity source, LivingEntity enemy) {
        if (source.getEntityWorld() != enemy.getEntityWorld()) {
            return;
        }
        Vec3d away = new Vec3d(source.getX() - enemy.getX(), 0.0D, source.getZ() - enemy.getZ());
        Vec3d direction = away.lengthSquared() > 1.0E-6D ? away.normalize() : Vec3d.ZERO;
        if (source instanceof MobEntity mobEntity) {
            double moveSpeed = safeAttribute(source, EntityAttributes.MOVEMENT_SPEED, 0.25D);
            double fleeDistance = Math.max(6.0D, moveSpeed * 16.0D);
            double tx = source.getX() + direction.x * fleeDistance;
            double tz = source.getZ() + direction.z * fleeDistance;
            mobEntity.getNavigation().startMovingTo(tx, source.getY(), tz, 1.25D * DUEL_MOVE_MULTIPLIER);
            mobEntity.setTarget(null);
            return;
        }
        source.setVelocity(source.getVelocity().multiply(0.4D).add(direction.multiply(0.22D * DUEL_MOVE_MULTIPLIER)));
    }

    private double safeAttribute(LivingEntity entity, RegistryEntry<EntityAttribute> attribute, double fallback) {
        var instance = entity.getAttributeInstance(attribute);
        if (instance == null) {
            return fallback;
        }
        return instance.getValue();
    }

    private int attackIntervalTicks(LivingEntity entity, long currentTick) {
        double speedPercent = skillRegistry.attackSpeedBuffPercent(entity, currentTick);
        double multiplier = Math.max(0.2D, 1.0D + speedPercent);
        int interval = (int) Math.round(10.0D / multiplier);
        return Math.max(2, interval);
    }

    private boolean shouldIgnoreFactionEnvironmentalDamage(DamageSource source) {
        if (skillDamageContextDepth > 0) {
            return false;
        }
        if (source.getAttacker() != null) {
            return false;
        }
        return source.isIn(DamageTypeTags.IS_FIRE)
                || source.isIn(DamageTypeTags.IS_FREEZING)
                || source.isIn(DamageTypeTags.IS_LIGHTNING);
    }

    private void tickFactionEnvironmentalProtection(MinecraftServer server) {
        for (UUID entityUuid : dataStore.allEntityFactions().keySet()) {
            Entity entity = findEntity(server, entityUuid);
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
                continue;
            }
            if (living.isOnFire()) {
                living.extinguish();
            }
            if (living.getFrozenTicks() > 0) {
                living.setFrozenTicks(0);
            }
        }
    }

    private void refreshFactionEquipmentBonuses(MinecraftServer server) {
        for (UUID entityUuid : dataStore.allEntityFactions().keySet()) {
            Entity entity = findEntity(server, entityUuid);
            if (entity instanceof LivingEntity living && living.isAlive()) {
                EquipmentAttributeNeutralizer.refresh(living);
            }
        }
    }

    private void runWithSkillDamageContext(Runnable action) {
        skillDamageContextDepth++;
        try {
            action.run();
        } finally {
            skillDamageContextDepth = Math.max(0, skillDamageContextDepth - 1);
        }
    }

    private Entity findEntity(MinecraftServer server, UUID uuid) {
        for (ServerWorld world : server.getWorlds()) {
            Entity entity = world.getEntity(uuid);
            if (entity != null) {
                return entity;
            }
        }
        return null;
    }

    public void bindSummonFaction(MinecraftServer server, LivingEntity owner, LivingEntity summon) {
        String ownerFactionId = dataStore.getEntityFaction(owner.getUuid()).orElse(null);
        if (ownerFactionId == null) {
            return;
        }
        dataStore.setEntityFaction(summon.getUuid(), ownerFactionId);
        MobCombatState state = dataStore.getOrCreateEntityState(summon.getUuid());
        state.setStar(growthConfigService.clampStar(summon, state.star()));
        growthConfigService.applyGrowthStats(summon, state.star());
        restoreEntityStateOnFactionAssign(summon);
        applyFactionVisual(summon, Faction.fromId(ownerFactionId));
        setEntityAiEnabled(summon, duelStarted);
        dataStore.markDirty();
    }

    private void restoreEntityStateOnFactionAssign(LivingEntity entity) {
        entity.setHealth(entity.getMaxHealth());
        mob_skill_utils.clearNegative(entity);
        if (entity.getFrozenTicks() > 0) {
            entity.setFrozenTicks(0);
        }
    }

    public void unbindSummonFaction(UUID summonUuid) {
        dataStore.removeEntityFaction(summonUuid);
        dataStore.markDirty();
    }

    public boolean areHostile(LivingEntity first, LivingEntity second) {
        String firstFaction = dataStore.getEntityFaction(first.getUuid()).orElse(null);
        String secondFaction = dataStore.getEntityFaction(second.getUuid()).orElse(null);
        if (firstFaction == null || secondFaction == null) {
            return false;
        }
        return !firstFaction.equals(secondFaction);
    }

    public int getEntityStar(UUID entityUuid) {
        return dataStore.getEntityState(entityUuid).map(MobCombatState::star).orElse(1);
    }

    private record DamageTextInfo(UUID targetUuid, UUID standUuid, long expireTick, long hardExpireTick, float amount, DamageTextType type, long lastUpdateTick) {
    }

    private enum DamageTextType {
        DAMAGE,
        HEAL,
        POISON,
        REFLECT
    }

    private void announceWinner(MinecraftServer server, int redAlive, int blueAlive) {
        if (redAlive > 0 && blueAlive > 0) {
            lastWinnerFactionId = null;
            return;
        }
        Faction winner = redAlive > 0 ? Faction.RED : Faction.BLUE;
        if (winner.id().equals(lastWinnerFactionId)) {
            return;
        }
        duelStarted = false;
        applyFactionMobAi(server, false);
        lastWinnerFactionId = winner.id();
        Text message = Text.literal("阵营决斗结束，胜者：" + winner.displayName()).formatted(winner.color());
        server.getPlayerManager().broadcast(message, false);
        broadcastDuelStats(server, winner.displayName());
    }

    private void onEntityKill(MinecraftServer server, LivingEntity killer, LivingEntity victim) {
        pendingKillCredits.remove(victim.getUuid());
        Text killText = Text.literal(victim.getType().getName().getString() + " 被 " + killer.getType().getName().getString() + " 击杀")
                .formatted(Formatting.GRAY);
        server.getPlayerManager().broadcast(killText, false);
        clearFactionDeathDrops(victim);
        duelStats.recordKill(killer, victim, dataStore);
        dataStore.removeEntityFaction(victim.getUuid());
        MobCombatState killerState = dataStore.getOrCreateEntityState(killer.getUuid());
        killerState.addKill();
        int before = killerState.star();
        int maxStar = growthConfigService.clampStar(killer, Integer.MAX_VALUE);
        int needKills = growthConfigService.killRequiredPerStar(killer);
        while (killerState.star() < maxStar && killerState.starKillCount() >= needKills) {
            killerState.setStar(killerState.star() + 1);
            killerState.resetKills();
        }
        killerState.setStar(growthConfigService.clampStar(killer, killerState.star()));
        growthConfigService.applyGrowthStats(killer, killerState.star());
        dataStore.markDirty();
        dataStore.getEntityFaction(killer.getUuid()).ifPresent(factionId -> applyFactionVisual(killer, Faction.fromId(factionId)));
        if (killerState.star() > before) {
            Text text = Text.literal(killer.getType().getName().getString() + " 升至 ☆" + killerState.star()).formatted(Formatting.GOLD);
            server.getPlayerManager().broadcast(text, false);
            dataStore.getEntityFaction(killer.getUuid()).ifPresent(factionId -> {
                Faction faction = Faction.fromId(factionId);
                List<LivingEntity> allies = collectFactionMembers(server, faction);
                List<LivingEntity> enemies = collectFactionMembers(server, faction == Faction.RED ? Faction.BLUE : Faction.RED);
                skillRegistry.onStarUp(server, killer, faction, allies, enemies);
            });
        }
    }

    private void clearFactionDeathDrops(LivingEntity victim) {
        if (!(victim.getEntityWorld() instanceof ServerWorld world)) {
            return;
        }
        var searchBox = victim.getBoundingBox().expand(2.0D);
        for (ItemEntity item : world.getEntitiesByClass(ItemEntity.class, searchBox, entity -> entity.squaredDistanceTo(victim) <= 9.0D)) {
            item.discard();
        }
        for (ExperienceOrbEntity orb : world.getEntitiesByClass(ExperienceOrbEntity.class, searchBox, entity -> entity.squaredDistanceTo(victim) <= 9.0D)) {
            orb.discard();
        }
    }

    private List<LivingEntity> collectFactionMembers(MinecraftServer server, Faction faction) {
        List<LivingEntity> members = new ArrayList<>();
        for (Map.Entry<UUID, String> entry : dataStore.allEntityFactions().entrySet()) {
            if (Faction.fromId(entry.getValue()) != faction) {
                continue;
            }
            Entity entity = findEntity(server, entry.getKey());
            if (entity instanceof LivingEntity living && living.isAlive()) {
                members.add(living);
            }
        }
        return members;
    }

    private void refreshFactionEntities(MinecraftServer server) {
        for (Map.Entry<UUID, String> entry : dataStore.allEntityFactions().entrySet()) {
            Entity entity = findEntity(server, entry.getKey());
            if (!(entity instanceof LivingEntity living)) {
                continue;
            }
            MobCombatState state = dataStore.getOrCreateEntityState(entry.getKey());
            state.setStar(growthConfigService.clampStar(living, state.star()));
            growthConfigService.applyGrowthStats(living, state.star());
            applyFactionVisual(living, Faction.fromId(entry.getValue()));
            setEntityAiEnabled(living, duelStarted);
        }
        dataStore.markDirty();
    }

    public MobGrowthConfigService.LoadReport reloadGrowthConfig(MinecraftServer server) {
        MobGrowthConfigService.LoadReport report = growthConfigService.reload();
        refreshFactionEntities(server);
        return report;
    }

    private boolean isFactionBadge(ItemStack stack) {
        return stack.isOf(CombatItems.FACTION_BADGE);
    }

    public void resetPlayer(ServerPlayerEntity player, int seconds) {
        PlayerCombatData data = new PlayerCombatData();
        dataStore.put(player.getUuid(), data);
        CombatNetworking.syncPlayerData(player, data);
    }

    public void resetAll(MinecraftServer server) {
        applyFactionMobAi(server, true);
        dataStore.resetAll();
        duelStarted = false;
        duelStats = new DuelStats();
        duelStartTick = 0L;
        lastWinnerFactionId = null;
        previousRedAlive = 0;
        previousBlueAlive = 0;
        pendingKillCredits.clear();
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            CombatNetworking.syncPlayerData(player, new PlayerCombatData());
        }
    }

    private void recordDamageEvent(LivingEntity target, float amount, DamageSource source, long currentTick) {
        if (!duelStarted || amount <= 0.0F) {
            return;
        }
        duelStats.recordDamageTaken(target, amount, dataStore);
        Entity attacker = source.getAttacker();
        if (attacker instanceof LivingEntity livingAttacker && livingAttacker != target) {
            duelStats.recordDamageDealt(livingAttacker, amount, dataStore);
            pendingKillCredits.put(target.getUuid(), new KillCredit(livingAttacker.getUuid(), currentTick + KILL_CREDIT_EXPIRE_TICKS));
        }
    }

    private void processDeferredKill(MinecraftServer server, LivingEntity victim, DamageSource source, long currentTick) {
        if (victim.isAlive()) {
            return;
        }
        String victimFaction = dataStore.getEntityFaction(victim.getUuid()).orElse(null);
        if (victimFaction == null) {
            return;
        }
        if (source.getAttacker() instanceof LivingEntity) {
            return;
        }
        KillCredit credit = pendingKillCredits.get(victim.getUuid());
        if (credit == null) {
            return;
        }
        if (currentTick > credit.expireTick()) {
            pendingKillCredits.remove(victim.getUuid());
            return;
        }
        Entity attacker = findEntity(server, credit.attackerUuid());
        if (!(attacker instanceof LivingEntity livingAttacker) || !livingAttacker.isAlive() || livingAttacker == victim) {
            pendingKillCredits.remove(victim.getUuid());
            return;
        }
        String attackerFaction = dataStore.getEntityFaction(livingAttacker.getUuid()).orElse(null);
        if (attackerFaction == null || attackerFaction.equals(victimFaction)) {
            pendingKillCredits.remove(victim.getUuid());
            return;
        }
        onEntityKill(server, livingAttacker, victim);
    }

    private void recordHealEvent(LivingEntity target, float amount) {
        if (!duelStarted || amount <= 0.0F) {
            return;
        }
        duelStats.recordHealing(target, amount, dataStore);
    }

    private void broadcastDuelStats(MinecraftServer server, String resultText) {
        long durationTicks = Math.max(0L, server.getTicks() - duelStartTick);
        double durationSeconds = durationTicks / 20.0D;
        server.getPlayerManager().broadcast(
                Text.literal(String.format(Locale.ROOT, "战斗统计（结果：%s，时长：%.1fs）", resultText, durationSeconds)).formatted(Formatting.AQUA),
                false);
        FactionStats red = duelStats.factionStats(Faction.RED.id());
        FactionStats blue = duelStats.factionStats(Faction.BLUE.id());
        server.getPlayerManager().broadcast(
                Text.literal(String.format(
                                Locale.ROOT,
                                "红方 伤害 %.1f 承伤 %.1f 治疗 %.1f 击杀 %d",
                                red.damageDealt(),
                                red.damageTaken(),
                                red.healingDone(),
                                red.kills()))
                        .formatted(Faction.RED.color()),
                false);
        server.getPlayerManager().broadcast(
                Text.literal(String.format(
                                Locale.ROOT,
                                "蓝方 伤害 %.1f 承伤 %.1f 治疗 %.1f 击杀 %d",
                                blue.damageDealt(),
                                blue.damageTaken(),
                                blue.healingDone(),
                                blue.kills()))
                        .formatted(Faction.BLUE.color()),
                false);
        List<EntityStats> redEntities = duelStats.entityStatsByFaction(Faction.RED.id());
        if (!redEntities.isEmpty()) {
            server.getPlayerManager().broadcast(Text.literal("红方个体统计：").formatted(Faction.RED.color()), false);
            for (EntityStats stat : redEntities) {
                server.getPlayerManager().broadcast(
                        Text.literal(String.format(
                                        Locale.ROOT,
                                        " - %s 伤害 %.1f 承伤 %.1f 治疗 %.1f 击杀 %d 死亡 %d",
                                        stat.name(),
                                        stat.damageDealt(),
                                        stat.damageTaken(),
                                        stat.healingDone(),
                                        stat.kills(),
                                        stat.deaths()))
                                .formatted(Faction.RED.color()),
                        false);
            }
        }
        List<EntityStats> blueEntities = duelStats.entityStatsByFaction(Faction.BLUE.id());
        if (!blueEntities.isEmpty()) {
            server.getPlayerManager().broadcast(Text.literal("蓝方个体统计：").formatted(Faction.BLUE.color()), false);
            for (EntityStats stat : blueEntities) {
                server.getPlayerManager().broadcast(
                        Text.literal(String.format(
                                        Locale.ROOT,
                                        " - %s 伤害 %.1f 承伤 %.1f 治疗 %.1f 击杀 %d 死亡 %d",
                                        stat.name(),
                                        stat.damageDealt(),
                                        stat.damageTaken(),
                                        stat.healingDone(),
                                        stat.kills(),
                                        stat.deaths()))
                                .formatted(Faction.BLUE.color()),
                        false);
            }
        }
        EntityStats topDamage = duelStats.topByDamage();
        if (topDamage != null) {
            server.getPlayerManager().broadcast(
                    Text.literal(String.format(
                                    Locale.ROOT,
                                    "MVP输出：%s（%s）伤害 %.1f",
                                    topDamage.name(),
                                    Faction.fromId(topDamage.factionId()).displayName(),
                                    topDamage.damageDealt()))
                            .formatted(Formatting.GOLD),
                    false);
        }
        duelStats = new DuelStats();
        duelStartTick = 0L;
    }

    public DuelSnapshot duelSnapshot(MinecraftServer server) {
        int redAlive = 0;
        int blueAlive = 0;
        for (Map.Entry<UUID, String> entry : dataStore.allEntityFactions().entrySet()) {
            Entity entity = findEntity(server, entry.getKey());
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
                continue;
            }
            Faction faction = Faction.fromId(entry.getValue());
            if (faction == Faction.RED) {
                redAlive++;
            } else if (faction == Faction.BLUE) {
                blueAlive++;
            }
        }
        String winner = "无";
        if (redAlive > 0 && blueAlive == 0) {
            winner = Faction.RED.displayName();
        } else if (blueAlive > 0 && redAlive == 0) {
            winner = Faction.BLUE.displayName();
        }
        return new DuelSnapshot(redAlive, blueAlive, winner);
    }

    private static final class DuelStats {
        private final Map<UUID, EntityStats> stats = new HashMap<>();

        private void recordDamageDealt(LivingEntity entity, float amount, CombatDataStore dataStore) {
            EntityStats stat = getOrCreate(entity, dataStore);
            if (stat != null) {
                stat.addDamageDealt(amount);
            }
        }

        private void recordDamageTaken(LivingEntity entity, float amount, CombatDataStore dataStore) {
            EntityStats stat = getOrCreate(entity, dataStore);
            if (stat != null) {
                stat.addDamageTaken(amount);
            }
        }

        private void recordHealing(LivingEntity entity, float amount, CombatDataStore dataStore) {
            EntityStats stat = getOrCreate(entity, dataStore);
            if (stat != null) {
                stat.addHealingDone(amount);
            }
        }

        private void recordKill(LivingEntity killer, LivingEntity victim, CombatDataStore dataStore) {
            EntityStats killerStat = getOrCreate(killer, dataStore);
            if (killerStat != null) {
                killerStat.addKill();
            }
            EntityStats victimStat = getOrCreate(victim, dataStore);
            if (victimStat != null) {
                victimStat.addDeath();
            }
        }

        private EntityStats topByDamage() {
            EntityStats best = null;
            for (EntityStats stat : stats.values()) {
                if (best == null || stat.damageDealt() > best.damageDealt()) {
                    best = stat;
                }
            }
            return best;
        }

        private FactionStats factionStats(String factionId) {
            double damageDealt = 0.0D;
            double damageTaken = 0.0D;
            double healingDone = 0.0D;
            int kills = 0;
            for (EntityStats stat : stats.values()) {
                if (!factionId.equals(stat.factionId())) {
                    continue;
                }
                damageDealt += stat.damageDealt();
                damageTaken += stat.damageTaken();
                healingDone += stat.healingDone();
                kills += stat.kills();
            }
            return new FactionStats(damageDealt, damageTaken, healingDone, kills);
        }

        private List<EntityStats> entityStatsByFaction(String factionId) {
            List<EntityStats> result = new ArrayList<>();
            for (EntityStats stat : stats.values()) {
                if (factionId.equals(stat.factionId())) {
                    result.add(stat);
                }
            }
            result.sort((a, b) -> {
                int byDamage = Double.compare(b.damageDealt(), a.damageDealt());
                if (byDamage != 0) {
                    return byDamage;
                }
                return Integer.compare(b.kills(), a.kills());
            });
            return result;
        }

        private EntityStats getOrCreate(LivingEntity entity, CombatDataStore dataStore) {
            String factionId = dataStore.getEntityFaction(entity.getUuid()).orElse(null);
            if (factionId == null) {
                return null;
            }
            return stats.computeIfAbsent(entity.getUuid(),
                    id -> new EntityStats(entity.getType().getName().getString(), factionId));
        }
    }

    private static final class EntityStats {
        private final String name;
        private final String factionId;
        private double damageDealt;
        private double damageTaken;
        private double healingDone;
        private int kills;
        private int deaths;

        private EntityStats(String name, String factionId) {
            this.name = name;
            this.factionId = factionId;
        }

        private void addDamageDealt(double value) {
            damageDealt += value;
        }

        private void addDamageTaken(double value) {
            damageTaken += value;
        }

        private void addHealingDone(double value) {
            healingDone += value;
        }

        private void addKill() {
            kills++;
        }

        private void addDeath() {
            deaths++;
        }

        private String name() {
            return name;
        }

        private String factionId() {
            return factionId;
        }

        private double damageDealt() {
            return damageDealt;
        }

        private double damageTaken() {
            return damageTaken;
        }

        private double healingDone() {
            return healingDone;
        }

        private int kills() {
            return kills;
        }

        private int deaths() {
            return deaths;
        }
    }

    private record FactionStats(double damageDealt, double damageTaken, double healingDone, int kills) {
    }

    public DuelPowerSnapshot duelPowerSnapshot(MinecraftServer server) {
        double redPower = 0.0D;
        double bluePower = 0.0D;
        for (Map.Entry<UUID, String> entry : dataStore.allEntityFactions().entrySet()) {
            Entity entity = findEntity(server, entry.getKey());
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
                continue;
            }
            int star = dataStore.getEntityState(entry.getKey()).map(MobCombatState::star).orElse(1);
            double power = growthConfigService.computeCombatPower(living, star);
            Faction faction = Faction.fromId(entry.getValue());
            if (faction == Faction.RED) {
                redPower += power;
            } else if (faction == Faction.BLUE) {
                bluePower += power;
            }
        }
        double total = redPower + bluePower;
        double diffPercent = total > 0.0D ? Math.abs(redPower - bluePower) * 100.0D / total : 0.0D;
        String leader = "均势";
        if (redPower > bluePower) {
            leader = Faction.RED.displayName();
        } else if (bluePower > redPower) {
            leader = Faction.BLUE.displayName();
        }
        return new DuelPowerSnapshot(redPower, bluePower, diffPercent, leader);
    }

    public record DuelSnapshot(int redAlive, int blueAlive, String winner) {
    }

    public record DuelControlResult(boolean success, String message) {
    }

    public record DuelPowerSnapshot(double redPower, double bluePower, double diffPercent, String leader) {
    }

    private record FactionEntity(LivingEntity entity, Faction faction) {
    }

    private record KillCredit(UUID attackerUuid, long expireTick) {
    }

    private void stopDuelInternal(MinecraftServer server) {
        duelStarted = false;
        duelStats = new DuelStats();
        duelStartTick = 0L;
        lastWinnerFactionId = null;
        previousRedAlive = 0;
        previousBlueAlive = 0;
        pendingKillCredits.clear();
        applyFactionMobAi(server, false);
    }

    private void applyFactionMobAi(MinecraftServer server, boolean aiEnabled) {
        for (UUID entityUuid : dataStore.allEntityFactions().keySet()) {
            Entity entity = findEntity(server, entityUuid);
            if (entity instanceof LivingEntity living) {
                setEntityAiEnabled(living, aiEnabled);
            }
        }
    }

    private void setEntityAiEnabled(LivingEntity entity, boolean aiEnabled) {
        if (!(entity instanceof MobEntity mobEntity)) {
            return;
        }
        mobEntity.setAiDisabled(!aiEnabled);
        if (!aiEnabled) {
            clearCombatTarget(mobEntity);
        }
    }
}
