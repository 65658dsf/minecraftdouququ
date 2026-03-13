package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

public final class glow_squid implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "催眠闪光";
    private static final String PASSIVE_TWO_NAME = "奇迹光辉";
    private static final int ACTIVE_COOLDOWN_TICKS = 10 * 20;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();

    public glow_squid(SkillCommonFunctions commonFunctions) {
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return;
        }
        for (var entity : world.iterateEntities()) {
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
                continue;
            }
            if (caster.squaredDistanceTo(living) > 25.0D) {
                continue;
            }
            living.removeStatusEffect(StatusEffects.INVISIBILITY);
            living.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 30, 0));
        }
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        if (enemies.isEmpty()) {
            return false;
        }
        LivingEntity enemy = enemies.get(Math.abs(caster.getRandom().nextInt()) % enemies.size());
        if (!enemy.isAlive()) {
            return false;
        }
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 10));
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 30, 2));
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        return false;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            mob_skill_utils.clearNegative(ally);
        }
        int blindCount = 0;
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 30, 0));
            blindCount++;
        }
        if (blindCount == 0) {
            return false;
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
