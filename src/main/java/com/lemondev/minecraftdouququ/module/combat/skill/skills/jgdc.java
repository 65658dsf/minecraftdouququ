package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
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
        int seconds = 6;
        xdwz.enterStealth(caster, seconds, currentTick);
        double clearRange = 48.0D;
        for (MobEntity entity : caster.getEntityWorld().getEntitiesByClass(MobEntity.class, caster.getBoundingBox().expand(clearRange), living -> living != caster && living.isAlive())) {
            LivingEntity target = entity.getTarget();
            if (target == caster) {
                entity.setTarget(null);
                entity.getNavigation().stop();
            }
        }
        return true;
    }
}
