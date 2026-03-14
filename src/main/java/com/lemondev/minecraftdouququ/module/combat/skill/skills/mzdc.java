package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;

public final class mzdc implements mob_skill_handler {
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
        LivingEntity target = mob_skill_utils.findLowestHealth(allies);
        if (target == null) {
            return false;
        }
        int roll = Math.abs(caster.getRandom().nextInt()) % 3;
        if (roll == 0) {
            commonFunctions.applyHealPerSecond(target, target.getMaxHealth() * 0.03D, 4, currentTick);
        } else if (roll == 1) {
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 4 * 20, 0));
        } else {
            commonFunctions.applyAttackBuffPercent(target, 0.2D, 4, currentTick);
        }
        return true;
    }
}
