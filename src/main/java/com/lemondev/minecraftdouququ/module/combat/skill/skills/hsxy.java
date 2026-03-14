package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;

public final class hsxy implements mob_skill_handler {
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
        int count = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            commonFunctions.applyAttackBuffPercent(ally, 0.15D, 6, currentTick);
            ally.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 6 * 20, 0));
            count++;
        }
        return count > 0;
    }
}
