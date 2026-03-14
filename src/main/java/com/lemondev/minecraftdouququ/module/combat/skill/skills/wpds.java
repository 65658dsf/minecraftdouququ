package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;

public final class wpds implements mob_skill_handler {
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
        LivingEntity target = allies.isEmpty() ? null : allies.get(Math.abs(caster.getRandom().nextInt()) % allies.size());
        if (target == null || !target.isAlive()) {
            return false;
        }
        double healPercent = mob_skill_utils.extractPercent(effectText, 15.0D) / 100.0D;
        target.heal((float) (target.getMaxHealth() * healPercent));
        return true;
    }
}
