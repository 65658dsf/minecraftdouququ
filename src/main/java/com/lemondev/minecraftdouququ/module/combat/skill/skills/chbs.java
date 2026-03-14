package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;

public final class chbs implements mob_skill_handler {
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
        if (allies.isEmpty()) {
            return false;
        }
        int seconds = com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils.extractSeconds(effectText, 6);
        int roll = Math.abs(caster.getRandom().nextInt()) % 3;
        boolean affected = false;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            if (roll == 0) {
                ally.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, seconds * 20, 0));
            } else if (roll == 1) {
                ally.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, seconds * 20, 0));
            } else {
                ally.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, seconds * 20, 0));
            }
            affected = true;
        }
        return affected;
    }
}
