package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;

public final class frec implements mob_skill_handler {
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
        double healPerSecondPercent = mob_skill_utils.extractPercent(damageFormula, 3.0D) / 100.0D;
        boolean affected = false;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            mob_skill_utils.clearNegative(ally);
            commonFunctions.applyHealPerSecond(ally, ally.getMaxHealth() * healPerSecondPercent, seconds, currentTick);
            affected = true;
        }
        return affected;
    }
}
