package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.attribute.AttackPower;
import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.world.ServerWorld;

final class fixed_mob_skill_support {
    private fixed_mob_skill_support() {
    }

    static boolean roll(LivingEntity entity, double chance) {
        return entity != null && entity.isAlive() && entity.getRandom().nextDouble() < chance;
    }

    static boolean damage(LivingEntity caster, LivingEntity enemy, double multiplier) {
        if (caster == null || enemy == null || !caster.isAlive() || !enemy.isAlive()) {
            return false;
        }
        if (!(enemy.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }
        float rawDamage = (float) Math.max(1.0D, AttackPower.read(caster, 1.0D) * multiplier);
        float finalDamage = mob_skill_utils.withStarCoefficient(caster, rawDamage);
        enemy.damage(world, caster.getDamageSources().mobAttack(caster), finalDamage);
        return true;
    }

    static void healPercent(LivingEntity target, double percent) {
        if (target == null || !target.isAlive() || percent <= 0.0D) {
            return;
        }
        target.heal((float) (target.getMaxHealth() * percent));
    }

    static void attackBuff(SkillCommonFunctions commonFunctions, LivingEntity target, double percent, int seconds, long currentTick) {
        if (target == null || !target.isAlive()) {
            return;
        }
        commonFunctions.applyAttackBuffPercent(target, percent, seconds, currentTick);
    }

    static void defenseBuff(SkillCommonFunctions commonFunctions, LivingEntity target, double percent, int seconds, long currentTick) {
        if (target == null || !target.isAlive()) {
            return;
        }
        commonFunctions.applyDefenseBuffPercent(target, percent, seconds, currentTick);
    }

    static void attackSpeedBuff(SkillCommonFunctions commonFunctions, LivingEntity target, double percent, int seconds, long currentTick) {
        if (target == null || !target.isAlive()) {
            return;
        }
        commonFunctions.applyAttackSpeedBuffPercent(target, percent, seconds, currentTick);
    }

    static void moveSpeedBuff(LivingEntity target, double percent, int seconds) {
        if (target == null || !target.isAlive() || seconds <= 0) {
            return;
        }
        int amplifier = Math.max(0, (int) Math.round(percent * 5.0D) - 1);
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, seconds * 20, amplifier));
    }

    static void blind(LivingEntity target, int seconds) {
        if (target == null || !target.isAlive() || seconds <= 0) {
            return;
        }
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, seconds * 20, 0));
    }

    static void poison(LivingEntity target, int seconds) {
        if (target == null || !target.isAlive() || seconds <= 0) {
            return;
        }
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, seconds * 20, 0));
    }

    static void slow(LivingEntity target, int seconds) {
        if (target == null || !target.isAlive() || seconds <= 0) {
            return;
        }
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, seconds * 20, 1));
    }

    static void root(LivingEntity target, int seconds) {
        if (target == null || !target.isAlive() || seconds <= 0) {
            return;
        }
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, seconds * 20, 10));
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, seconds * 20, 2));
    }

    static void buffAllies(
            SkillCommonFunctions commonFunctions,
            List<LivingEntity> allies,
            double attackPercent,
            double defensePercent,
            double attackSpeedPercent,
            double moveSpeedPercent,
            int seconds,
            long currentTick
    ) {
        for (LivingEntity ally : allies) {
            if (ally == null || !ally.isAlive()) {
                continue;
            }
            if (attackPercent != 0.0D) {
                attackBuff(commonFunctions, ally, attackPercent, seconds, currentTick);
            }
            if (defensePercent != 0.0D) {
                defenseBuff(commonFunctions, ally, defensePercent, seconds, currentTick);
            }
            if (attackSpeedPercent != 0.0D) {
                attackSpeedBuff(commonFunctions, ally, attackSpeedPercent, seconds, currentTick);
            }
            if (moveSpeedPercent != 0.0D) {
                moveSpeedBuff(ally, moveSpeedPercent, seconds);
            }
        }
    }
}
