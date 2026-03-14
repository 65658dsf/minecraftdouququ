package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;

// 鸡技能-晨曦报晓
public final class cxbx implements mob_skill_handler {
    private static final Pattern PERCENT_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)%");
    private static final Set<RegistryEntry<StatusEffect>> REMOVABLE_EFFECTS = Set.of(
            StatusEffects.SLOWNESS,
            StatusEffects.MINING_FATIGUE,
            StatusEffects.WEAKNESS,
            StatusEffects.BLINDNESS,
            StatusEffects.NAUSEA,
            StatusEffects.DARKNESS);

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
        double healPercent = extractPercent(effectText, 15.0D) / 100.0D;
        boolean affected = false;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            for (RegistryEntry<StatusEffect> effect : REMOVABLE_EFFECTS) {
                ally.removeStatusEffect(effect);
            }
            ally.heal((float) (ally.getMaxHealth() * healPercent));
            affected = true;
        }
        return affected;
    }

    private double extractPercent(String text, double fallback) {
        Matcher matcher = PERCENT_PATTERN.matcher(text == null ? "" : text);
        if (matcher.find()) {
            return Double.parseDouble(matcher.group(1));
        }
        return fallback;
    }
}
