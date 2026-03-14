package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;

public final class jgdc implements mob_skill_handler {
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
        boolean healed = false;
        float selfMissing = caster.getMaxHealth() - caster.getHealth();
        if (selfMissing > 0.0F) {
            caster.heal(caster.getMaxHealth() * 0.2F);
            healed = true;
        } else {
            LivingEntity lowest = mob_skill_utils.findLowestHealth(allies);
            if (lowest != null) {
                lowest.heal(lowest.getMaxHealth() * 0.2F);
                healed = true;
            }
        }
        return healed;
    }
}
