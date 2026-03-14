package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public final class czgn implements mob_skill_handler {
    private static final Pattern MULTIPLIER_PATTERN = Pattern.compile("\\*(\\d+(?:\\.\\d+)?)");

    @Override
    public boolean onActive(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity caster,
            List<LivingEntity> allies,
            LivingEntity enemy,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        if (enemy == null || !enemy.isAlive()) {
            return false;
        }
        if (!(enemy.getEntityWorld() instanceof ServerWorld enemyWorld)) {
            return false;
        }
        var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        float base = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        float multiplier = (float) extractMultiplier(damageFormula, 1.5D);
        enemy.damage(enemyWorld, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, base * multiplier));
        int seconds = mob_skill_utils.extractSeconds(effectText, 3);
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, seconds * 20, 0));
        return true;
    }

    private double extractMultiplier(String formula, double fallback) {
        Matcher matcher = MULTIPLIER_PATTERN.matcher(formula == null ? "" : formula);
        double last = fallback;
        while (matcher.find()) {
            last = Double.parseDouble(matcher.group(1));
        }
        return last;
    }
}
