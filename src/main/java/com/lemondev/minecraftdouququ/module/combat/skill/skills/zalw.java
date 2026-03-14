package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;

public final class zalw implements mob_skill_handler {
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
        LivingEntity highestHealthAlly = null;
        float highestHealth = Float.NEGATIVE_INFINITY;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            if (ally.getMaxHealth() > highestHealth) {
                highestHealth = ally.getMaxHealth();
                highestHealthAlly = ally;
            }
        }
        if (highestHealthAlly == null) {
            return false;
        }
        int seconds = 8;
        if ((caster.getRandom().nextInt() & 1) == 0) {
            commonFunctions.applyAttackBuffPercent(highestHealthAlly, 0.3D, seconds, currentTick);
        } else {
            highestHealthAlly.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, seconds * 20, 1));
        }
        return true;
    }
}
