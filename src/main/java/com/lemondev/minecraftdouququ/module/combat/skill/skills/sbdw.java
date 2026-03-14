package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;

// 技能
public final class sbdw implements mob_skill_handler {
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
        if (enemy == null || !enemy.isAlive()) {
            return false;
        }
        int seconds = mob_skill_utils.extractSeconds(effectText, 4);
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, seconds * 20, 0));
        enemy.removeStatusEffect(StatusEffects.INVISIBILITY);
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, seconds * 20, 0));
        return true;
    }
}
