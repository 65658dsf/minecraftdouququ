package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;

public final class ymhd implements mob_skill_handler {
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
        LivingEntity lowest = mob_skill_utils.findLowestHealth(allies);
        if (lowest == null) {
            return false;
        }
        double percent = mob_skill_utils.extractPercent(damageFormula, 15.0D) / 100.0D;
        int seconds = mob_skill_utils.extractSeconds(effectText, 5);
        commonFunctions.applyTemporaryMaxHealthPercent(lowest, percent, seconds, currentTick);
        return true;
    }
}
