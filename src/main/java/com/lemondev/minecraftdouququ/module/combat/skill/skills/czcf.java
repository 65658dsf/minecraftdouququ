package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;

public final class czcf implements mob_skill_handler {
    private static final int BLESS_TICKS = 5 * 20;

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
        LivingEntity lowest = mob_skill_utils.findLowestHealth(allies);
        if (lowest == null) {
            return false;
        }
        lowest.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, BLESS_TICKS, 2));
        return true;
    }
}
