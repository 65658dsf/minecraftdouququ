package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;

public final class jdrm implements mob_skill_handler {
    @Override
    public boolean onBeforePhysicalDamage(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity target,
            LivingEntity attacker,
            float incomingDamage,
            List<LivingEntity> allies,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        if (attacker == null || !attacker.isAlive()) {
            return false;
        }
        double chance = mob_skill_utils.extractPercent(effectText, 15.0D) / 100.0D;
        if (target.getRandom().nextDouble() >= chance) {
            return false;
        }
        int seconds = mob_skill_utils.extractSeconds(effectText, 1);
        attacker.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, seconds * 20, 1));
        return true;
    }
}
