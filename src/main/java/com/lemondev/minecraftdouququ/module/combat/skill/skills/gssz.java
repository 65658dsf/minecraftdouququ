package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;

public final class gssz implements mob_skill_handler {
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
        if (attacker == null) {
            return false;
        }
        if (target.squaredDistanceTo(attacker) > 9.0D) {
            return false;
        }
        double chance = mob_skill_utils.extractPercent(effectText, 20.0D) / 100.0D;
        return target.getRandom().nextDouble() < chance;
    }
}
