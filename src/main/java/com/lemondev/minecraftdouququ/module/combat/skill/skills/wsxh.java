package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;

public final class wsxh implements mob_skill_handler {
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
        if (enemy.squaredDistanceTo(caster) > 64.0D) {
            return false;
        }
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 10));
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 30, 2));
        return true;
    }
}
