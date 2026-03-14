package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;

public final class gghl implements mob_skill_handler {
    private static final Pattern SPEED_PERCENT_PATTERN = Pattern.compile("移速\\+(\\d+(?:\\.\\d+)?)%");
    private static final Pattern ATTACK_SPEED_PERCENT_PATTERN = Pattern.compile("攻速\\+(\\d+(?:\\.\\d+)?)%");
    private static final Pattern SECOND_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)秒");
    private static final double RANGE_SQUARED = 8.0D * 8.0D;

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
        double speedPercent = extractPercent(SPEED_PERCENT_PATTERN, effectText, 20.0D);
        double attackSpeedPercent = extractPercent(ATTACK_SPEED_PERCENT_PATTERN, effectText, 10.0D);
        int seconds = extractSeconds(effectText, 3);
        int duration = seconds * 20;
        int speedAmplifier = toAmplifier(speedPercent);
        int hasteAmplifier = toAmplifier(attackSpeedPercent);
        int affected = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive() || ally == caster) {
                continue;
            }
            if (caster.squaredDistanceTo(ally) > RANGE_SQUARED) {
                continue;
            }
            if (speedPercent > 0.0D) {
                ally.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, duration, speedAmplifier));
            }
            if (attackSpeedPercent > 0.0D) {
                ally.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, duration, hasteAmplifier));
            }
            affected++;
        }
        return affected > 0;
    }

    private int toAmplifier(double percent) {
        if (percent <= 0.0D) {
            return 0;
        }
        return Math.max(0, (int) Math.round(percent / 20.0D) - 1);
    }

    private double extractPercent(Pattern pattern, String text, double fallback) {
        Matcher matcher = pattern.matcher(text == null ? "" : text);
        if (matcher.find()) {
            return Double.parseDouble(matcher.group(1));
        }
        return fallback;
    }

    private int extractSeconds(String text, int fallback) {
        Matcher matcher = SECOND_PATTERN.matcher(text == null ? "" : text);
        if (matcher.find()) {
            return Math.max(1, (int) Math.round(Double.parseDouble(matcher.group(1))));
        }
        return fallback;
    }
}
