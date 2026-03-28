package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;

public final class jdxb implements mob_skill_handler {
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
        int affected = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive() || caster.squaredDistanceTo(ally) > 64.0D) {
                continue;
            }
            commonFunctions.applyDefenseBuffValue(ally, 5.0D, 5, currentTick);
            affected++;
        }
        return affected > 0;
    }
}
