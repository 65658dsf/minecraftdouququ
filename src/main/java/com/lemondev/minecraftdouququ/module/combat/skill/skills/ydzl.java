package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.server.MinecraftServer;

public final class ydzl implements mob_skill_handler {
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
        LivingEntity bestAlly = null;
        double bestAttack = Double.NEGATIVE_INFINITY;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            var attackAttr = ally.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            double attack = attackAttr != null ? attackAttr.getValue() : 1.0D;
            if (attack > bestAttack) {
                bestAttack = attack;
                bestAlly = ally;
            }
        }
        if (bestAlly == null) {
            return false;
        }
        commonFunctions.applyCritChanceBuffPercent(bestAlly, 0.1D, 4, currentTick);
        commonFunctions.applyCritDamageBuffPercent(bestAlly, 0.2D, 4, currentTick);
        return true;
    }
}
