package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;

public final class yfgm implements mob_skill_handler {
    @Override
    public boolean onAllySkillCast(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity self,
            LivingEntity allyCaster,
            LivingEntity allyTarget,
            List<LivingEntity> allies,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        if (!allies.contains(allyCaster) || !self.isAlive()) {
            return false;
        }
        double healPercent = mob_skill_utils.extractPercent(effectText, 5.0D) / 100.0D;
        self.heal((float) (self.getMaxHealth() * healPercent));
        int seconds = mob_skill_utils.extractSeconds(effectText, 1);
        self.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, seconds * 20, 0));
        return true;
    }
}
