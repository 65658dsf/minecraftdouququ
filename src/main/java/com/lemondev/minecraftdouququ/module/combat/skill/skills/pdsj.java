package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;

public final class pdsj implements mob_skill_handler {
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
        int affected = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            commonFunctions.applyAttackSpeedBuffPercent(ally, 0.3D, 5, currentTick);
            commonFunctions.applyMoveSpeedBuffPercent(ally, 0.2D, 5, currentTick);
            affected++;
        }
        return affected > 0;
    }
}
