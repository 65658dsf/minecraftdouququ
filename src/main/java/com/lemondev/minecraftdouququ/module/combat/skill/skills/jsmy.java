package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;

public final class jsmy implements mob_skill_handler {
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
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            commonFunctions.applyHealPerSecond(ally, ally.getMaxHealth() * 0.03D, 6, currentTick);
        }
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 6 * 20, 0));
        }
        return true;
    }
}
