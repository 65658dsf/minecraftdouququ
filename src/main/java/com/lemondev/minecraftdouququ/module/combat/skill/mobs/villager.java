package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

@SuppressWarnings("unused")
public final class villager implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "紧急交易";
    private static final String PASSIVE_TWO_NAME = "村庄英雄";
    private static final int ACTIVE_COOLDOWN_TICKS = 9 * 20;
    private static final int ACTIVE_BUFF_TICKS = 4 * 20;
    private static final int GOLEM_DURATION_TICKS = 3 * 20;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Boolean> golemSummoned = new HashMap<>();
    private final Map<UUID, Long> regenerationUntil = new HashMap<>();
    private final java.util.List<GolemInfo> golems = new java.util.ArrayList<>();

    public villager(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        for (int i = golems.size() - 1; i >= 0; i--) {
            GolemInfo info = golems.get(i);
            if (currentTick <= info.expireTick()) {
                continue;
            }
            if (caster.getEntityWorld() instanceof ServerWorld world) {
                var e = world.getEntity(info.uuid());
                if (e != null) {
                    e.discard();
                }
            }
            golems.remove(i);
        }
        var server = caster.getEntityWorld().getServer();
        if (server == null) {
            return;
        }
        regenerationUntil.entrySet().removeIf(entry -> {
            if (currentTick > entry.getValue()) {
                return true;
            }
            Entity entity = findEntity(server, entry.getKey());
            if (!(entity instanceof LivingEntity ally) || !ally.isAlive()) {
                return true;
            }
            ally.heal(ally.getMaxHealth() * 0.03F / 20.0F);
            return false;
        });
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        if (allies.isEmpty()) {
            return false;
        }
        LivingEntity ally = allies.get(Math.abs(caster.getRandom().nextInt()) % allies.size());
        if (!ally.isAlive()) {
            return false;
        }
        if ((caster.getRandom().nextInt() & 1) == 0) {
            regenerationUntil.put(ally.getUuid(), currentTick + ACTIVE_BUFF_TICKS);
        } else {
            ally.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, ACTIVE_BUFF_TICKS, 0));
        }
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        if (target.getHealth() > target.getMaxHealth() * 0.3F || golemSummoned.getOrDefault(target.getUuid(), false)) {
            return false;
        }
        if (!(target.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }
        IronGolemEntity golem = EntityType.IRON_GOLEM.create(world, SpawnReason.EVENT);
        if (golem == null) {
            return false;
        }
        golem.refreshPositionAndAngles(target.getX() + 1.2D, target.getY(), target.getZ() + 0.8D, target.getYaw(), 0.0F);
        world.spawnEntity(golem);
        golemSummoned.put(target.getUuid(), true);
        long expireTick = currentTick + GOLEM_DURATION_TICKS;
        golems.add(new GolemInfo(golem.getUuid(), expireTick));
        summon_tracker.register(target, golem, expireTick, "铁哥救我");
        return false;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        int count = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            ally.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 6 * 20, 0));
            ally.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 6 * 20, 0));
            count++;
        }
        if (count == 0) {
            return false;
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }

    private record GolemInfo(UUID uuid, long expireTick) {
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
}
