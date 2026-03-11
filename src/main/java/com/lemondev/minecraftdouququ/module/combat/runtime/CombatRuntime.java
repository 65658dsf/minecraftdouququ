package com.lemondev.minecraftdouququ.module.combat.runtime;

import com.lemondev.minecraftdouququ.MinecraftDouququMod;
import com.lemondev.minecraftdouququ.module.combat.data.CombatDataStore;
import com.lemondev.minecraftdouququ.module.combat.data.MarkArea;
import com.lemondev.minecraftdouququ.module.combat.data.PlayerCombatData;
import com.lemondev.minecraftdouququ.module.combat.faction.Faction;
import com.lemondev.minecraftdouququ.module.combat.item.CombatItems;
import com.lemondev.minecraftdouququ.module.combat.network.CombatNetworking;
import com.lemondev.minecraftdouququ.module.combat.skill.FactionMarkSkill;
import com.lemondev.minecraftdouququ.module.combat.skill.SkillManager;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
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
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.BlockPos;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class CombatRuntime {
    private static final Identifier FACTION_MARK_SKILL_ID = Identifier.of(MinecraftDouququMod.MOD_ID, "faction_mark");
    private static final double DUEL_TARGET_RANGE = 20.0D;
    private static final double DUEL_MELEE_RANGE = 2.6D;
    private static final CombatRuntime INSTANCE = new CombatRuntime();

    private final CombatDataStore dataStore = new CombatDataStore();
    private final SkillManager skillManager = new SkillManager(dataStore);
    private String lastWinnerFactionId;

    private CombatRuntime() {
    }

    public static CombatRuntime get() {
        return INSTANCE;
    }

    public void initialize() {
        CombatItems.initialize();
        CombatNetworking.registerServer();
        skillManager.register(new FactionMarkSkill());
        ServerLifecycleEvents.SERVER_STARTED.register(server -> dataStore.init(server));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> dataStore.saveIfDirty());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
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
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> onRightClickEntity(player, hand, entity));
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> onLeftClickBlock(player, hand));
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> onLeftClickEntity(player, hand, entity));
    }

    private TypedActionResult<ItemStack> onUseItem(PlayerEntity player, net.minecraft.world.World world, Hand hand) {
        if (world.isClient()) {
            return TypedActionResult.pass(player.getStackInHand(hand));
        }
        if (!isFactionBadge(player.getStackInHand(hand))) {
            return TypedActionResult.pass(player.getStackInHand(hand));
        }
        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
        if (player.isSneaking()) {
            handleShiftMark(serverPlayer);
            return TypedActionResult.success(player.getStackInHand(hand));
        }
        boolean casted = skillManager.cast(FACTION_MARK_SKILL_ID, serverPlayer.getServer(), serverPlayer);
        if (!casted) {
            long remaining = skillManager.remainingFactionSkillCooldown(serverPlayer.getServer(), serverPlayer);
            if (remaining > 0) {
                serverPlayer.sendMessage(Text.literal("技能冷却中: " + remaining / 20.0 + "秒").formatted(Formatting.RED), true);
            } else {
                serverPlayer.sendMessage(Text.literal("请先使用Shift+右键标记范围").formatted(Formatting.YELLOW), true);
            }
        }
        return TypedActionResult.success(player.getStackInHand(hand));
    }

    private ActionResult onRightClickEntity(PlayerEntity player, Hand hand, Entity entity) {
        if (player.getWorld().isClient()) {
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

    private ActionResult onLeftClickEntity(PlayerEntity player, Hand hand, Entity entity) {
        if (player.getWorld().isClient()) {
            return ActionResult.PASS;
        }
        if (!isFactionBadge(player.getStackInHand(hand))) {
            return ActionResult.PASS;
        }
        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
        markEntityFaction(serverPlayer, entity, Faction.RED);
        return ActionResult.SUCCESS;
    }

    private ActionResult onLeftClickBlock(PlayerEntity player, Hand hand) {
        if (player.getWorld().isClient()) {
            return ActionResult.PASS;
        }
        if (!isFactionBadge(player.getStackInHand(hand))) {
            return ActionResult.PASS;
        }
        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
        PlayerCombatData data = dataStore.getOrCreate(serverPlayer.getUuid());
        if (player.isSneaking()) {
            data.setMarkStart(null);
            dataStore.markDirty();
            CombatNetworking.syncPlayerData(serverPlayer, data);
            serverPlayer.sendMessage(Text.literal("已清除待选起点").formatted(Formatting.GRAY), true);
            return ActionResult.SUCCESS;
        }
        data.setMarkedArea(null);
        data.setMarkStart(null);
        dataStore.markDirty();
        CombatNetworking.syncPlayerData(serverPlayer, data);
        serverPlayer.sendMessage(Text.literal("已清除阵营范围标记").formatted(Formatting.GRAY), true);
        return ActionResult.SUCCESS;
    }

    private void handleShiftMark(ServerPlayerEntity player) {
        HitResult hitResult = player.raycast(64.0D, 1.0F, false);
        if (!(hitResult instanceof BlockHitResult blockHitResult)) {
            player.sendMessage(Text.literal("请将准星对准方块后再标记").formatted(Formatting.RED), true);
            return;
        }
        BlockPos current = blockHitResult.getBlockPos();
        PlayerCombatData data = dataStore.getOrCreate(player.getUuid());
        if (data.markStart() == null) {
            data.setMarkStart(current);
            dataStore.markDirty();
            CombatNetworking.syncPlayerData(player, data);
            player.sendMessage(Text.literal("范围起点: " + formatPos(current)).formatted(Formatting.GREEN), true);
            return;
        }
        MarkArea area = MarkArea.between(data.markStart(), current);
        data.setMarkedArea(area);
        data.setMarkStart(null);
        applyFactionToArea(player, area, Faction.BLUE);
        dataStore.markDirty();
        CombatNetworking.syncPlayerData(player, data);
        player.sendMessage(Text.literal("范围完成: " + formatPos(area.min()) + " -> " + formatPos(area.max())).formatted(Formatting.AQUA), true);
    }

    private void markEntityFaction(ServerPlayerEntity operator, Entity entity, Faction faction) {
        dataStore.setEntityFaction(entity.getUuid(), faction.id());
        applyFactionVisual(entity, faction);
        Text message = Text.literal("已标记 " + entity.getName().getString() + " 为" + faction.displayName()).formatted(faction.color());
        operator.sendMessage(message, true);
    }

    private void applyFactionToArea(ServerPlayerEntity operator, MarkArea area, Faction faction) {
        Box box = new Box(
                area.min().getX(),
                area.min().getY(),
                area.min().getZ(),
                area.max().getX() + 1,
                area.max().getY() + 1,
                area.max().getZ() + 1
        );
        List<LivingEntity> entities = operator.getWorld().getEntitiesByClass(LivingEntity.class, box, entity -> entity.isAlive() && entity != operator);
        for (LivingEntity entity : entities) {
            dataStore.setEntityFaction(entity.getUuid(), faction.id());
            applyFactionVisual(entity, faction);
        }
        operator.sendMessage(Text.literal("范围内已标记实体: " + entities.size() + "，阵营: " + faction.displayName()).formatted(faction.color()), true);
    }

    private void applyFactionVisual(Entity entity, Faction faction) {
        entity.setCustomName(Text.literal(entity.getName().getString()).formatted(faction.color()));
        entity.setCustomNameVisible(true);
        if (entity.getWorld() instanceof ServerWorld serverWorld) {
            if (faction == Faction.RED) {
                serverWorld.spawnParticles(ParticleTypes.FLAME, entity.getX(), entity.getBodyY(0.7D), entity.getZ(), 14, 0.35D, 0.35D, 0.35D, 0.01D);
                return;
            }
            serverWorld.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, entity.getX(), entity.getBodyY(0.7D), entity.getZ(), 14, 0.35D, 0.35D, 0.35D, 0.01D);
        }
    }

    private void driveFactionDuel(MinecraftServer server) {
        Map<UUID, String> factionMap = dataStore.allEntityFactions();
        if (factionMap.isEmpty()) {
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
        if (active.isEmpty()) {
            lastWinnerFactionId = null;
            return;
        }
        for (FactionEntity entry : active.values()) {
            LivingEntity enemy = findNearestEnemy(entry.entity(), entry.faction(), active.values());
            if (enemy == null) {
                continue;
            }
            if (entry.entity() instanceof MobEntity mobEntity) {
                mobEntity.setTarget(enemy);
            }
            if (entry.entity().squaredDistanceTo(enemy) <= DUEL_MELEE_RANGE * DUEL_MELEE_RANGE && server.getTicks() % 10 == 0) {
                float attackDamage = (float) entry.entity().getAttributeValue(EntityAttributes.ATTACK_DAMAGE);
                float finalDamage = attackDamage > 0 ? attackDamage : 1.0F;
                enemy.damage(entry.entity().getDamageSources().mobAttack(entry.entity()), finalDamage);
            }
        }
        int redAlive = 0;
        int blueAlive = 0;
        for (FactionEntity entry : active.values()) {
            if (entry.faction() == Faction.RED) {
                redAlive++;
            } else if (entry.faction() == Faction.BLUE) {
                blueAlive++;
            }
        }
        announceWinner(server, redAlive, blueAlive);
    }

    private LivingEntity findNearestEnemy(LivingEntity source, Faction sourceFaction, Iterable<FactionEntity> entries) {
        LivingEntity nearest = null;
        double nearestDistance = DUEL_TARGET_RANGE * DUEL_TARGET_RANGE;
        for (FactionEntity entry : entries) {
            if (entry.entity() == source || entry.faction() == sourceFaction) {
                continue;
            }
            if (entry.entity().getWorld() != source.getWorld()) {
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

    private Entity findEntity(MinecraftServer server, UUID uuid) {
        for (ServerWorld world : server.getWorlds()) {
            Entity entity = world.getEntity(uuid);
            if (entity != null) {
                return entity;
            }
        }
        return null;
    }

    private void announceWinner(MinecraftServer server, int redAlive, int blueAlive) {
        if (redAlive > 0 && blueAlive > 0) {
            lastWinnerFactionId = null;
            return;
        }
        if (redAlive == 0 && blueAlive == 0) {
            lastWinnerFactionId = null;
            return;
        }
        Faction winner = redAlive > 0 ? Faction.RED : Faction.BLUE;
        if (winner.id().equals(lastWinnerFactionId)) {
            return;
        }
        lastWinnerFactionId = winner.id();
        Text message = Text.literal("阵营决斗结束，胜者：" + winner.displayName()).formatted(winner.color());
        server.getPlayerManager().broadcast(message, false);
    }

    private String formatPos(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }

    private boolean isFactionBadge(ItemStack stack) {
        return stack.isOf(CombatItems.FACTION_BADGE);
    }

    public void resetPlayer(ServerPlayerEntity player, int seconds) {
        PlayerCombatData data = new PlayerCombatData();
        if (seconds > 0) {
            long now = player.getServer().getOverworld().getTime();
            data.setFactionSkillCooldownEndTick(now + seconds * 20L);
        }
        dataStore.put(player.getUuid(), data);
        CombatNetworking.syncPlayerData(player, data);
    }

    public void resetAll(MinecraftServer server) {
        dataStore.resetAll();
        lastWinnerFactionId = null;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            CombatNetworking.syncPlayerData(player, new PlayerCombatData());
        }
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

    public record DuelSnapshot(int redAlive, int blueAlive, String winner) {
    }

    private record FactionEntity(LivingEntity entity, Faction faction) {
    }
}
