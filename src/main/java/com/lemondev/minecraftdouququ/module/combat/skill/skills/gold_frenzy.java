package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;

public final class gold_frenzy implements mob_skill_handler {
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
        if (!fixed_mob_skill_support.roll(target, 0.20D)) {
            return false;
        }
        fixed_mob_skill_support.attackBuff(commonFunctions, target, 0.20D, 2, currentTick);
        fixed_mob_skill_support.moveSpeedBuff(commonFunctions, target, 0.20D, 2, currentTick);
        return true;
    }
}
