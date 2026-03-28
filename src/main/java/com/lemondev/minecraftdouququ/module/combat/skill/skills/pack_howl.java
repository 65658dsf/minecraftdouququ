package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;

public final class pack_howl implements mob_skill_handler {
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
        fixed_mob_skill_support.buffAllies(commonFunctions, allies, 0.0D, 0.0D, 0.12D, 0.0D, 2, currentTick);
        return true;
    }
}
