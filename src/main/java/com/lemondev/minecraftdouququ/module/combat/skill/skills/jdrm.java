package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public final class jdrm implements mob_skill_handler {
    private static final Pattern MULTIPLIER_PATTERN = Pattern.compile("\\*(\\d+(?:\\.\\d+)?)");

    @Override
    public boolean onBeforePhysicalDamage(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity target,
            LivingEntity attacker,
            float incomingDamage,
            List<LivingEntity> allies,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        if (attacker == null || !attacker.isAlive()) {
            return false;
        }
        double chance = mob_skill_utils.extractPercent(effectText, 15.0D) / 100.0D;
        if (target.getRandom().nextDouble() >= chance) {
            return false;
        }
        int seconds = mob_skill_utils.extractSeconds(effectText, 1);
        double reflectMultiplier = extractReflectMultiplier(damageFormula, 0.3D);
        float reflectDamage = Math.max(0.0F, incomingDamage * (float) reflectMultiplier);
        if (reflectDamage > 0.0F && attacker.getEntityWorld() instanceof ServerWorld world) {
            attacker.damage(world, target.getDamageSources().mobAttack(target), reflectDamage);
        }
        attacker.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, seconds * 20, 1));
        return true;
    }

    private double extractReflectMultiplier(String formula, double fallback) {
        Matcher matcher = MULTIPLIER_PATTERN.matcher(formula == null ? "" : formula);
        if (matcher.find()) {
            return Double.parseDouble(matcher.group(1));
        }
        return fallback;
    }
}
