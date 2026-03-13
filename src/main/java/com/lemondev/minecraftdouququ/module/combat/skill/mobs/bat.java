package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

@SuppressWarnings("unused")
public final class bat implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "声波定位";
    private static final String PASSIVE_TWO_NAME = "惊扰群飞";
    private static final int ACTIVE_COOLDOWN_TICKS = 8 * 20;
    private static final int ACTIVE_DURATION_TICKS = 4 * 20;
    private static final int STARUP_DURATION_TICKS = 5 * 20;
    private static final double DODGE_CHANCE = 0.3D;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();

    public bat(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        caster.removeStatusEffect(StatusEffects.BLINDNESS);
        caster.removeStatusEffect(StatusEffects.DARKNESS);
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        int affected = 0;
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, ACTIVE_DURATION_TICKS, 0));
            enemy.removeStatusEffect(StatusEffects.INVISIBILITY);
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, ACTIVE_DURATION_TICKS, 0));
            affected++;
        }
        if (affected == 0) {
            return false;
        }
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        return target.getRandom().nextDouble() < DODGE_CHANCE;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        int affected = 0;
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, STARUP_DURATION_TICKS, 1));
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, STARUP_DURATION_TICKS, 0));
            affected++;
        }
        if (affected == 0) {
            return false;
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
