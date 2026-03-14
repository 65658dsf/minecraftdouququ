package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public final class sdxq implements mob_skill_handler {
    private static final double HEAL_RADIUS = 3.0D;
    private static final double HEAL_RADIUS_SQUARED = HEAL_RADIUS * HEAL_RADIUS;

    @Override
    public boolean onStarUp(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity caster,
            List<LivingEntity> allies,
            List<LivingEntity> enemies,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        int seconds = mob_skill_utils.extractSeconds(effectText, 5);
        caster.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, seconds * 20, 0));
        caster.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, seconds * 20, 10));
        caster.setVelocity(0.0D, 0.0D, 0.0D);
        spawnHealRangeRing(caster);
        int count = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            if (caster.squaredDistanceTo(ally) > HEAL_RADIUS_SQUARED) {
                continue;
            }
            commonFunctions.applyHealPerSecond(ally, ally.getMaxHealth() * 0.05D, seconds, currentTick);
            count++;
        }
        return count > 0;
    }

    private void spawnHealRangeRing(LivingEntity caster) {
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return;
        }
        int points = 36;
        double y = caster.getY() + 0.1D;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points;
            double px = caster.getX() + Math.cos(angle) * HEAL_RADIUS;
            double pz = caster.getZ() + Math.sin(angle) * HEAL_RADIUS;
            world.spawnParticles(ParticleTypes.HAPPY_VILLAGER, px, y, pz, 2, 0.03D, 0.02D, 0.03D, 0.0D);
        }
    }
}
