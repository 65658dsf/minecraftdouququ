package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.server.MinecraftServer;

public final class lgzl implements mob_skill_handler {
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
        LivingEntity highestAttackAlly = null;
        double highestAttack = Double.NEGATIVE_INFINITY;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            var attackAttr = ally.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            double attack = attackAttr != null ? attackAttr.getValue() : 1.0D;
            if (attack > highestAttack) {
                highestAttack = attack;
                highestAttackAlly = ally;
            }
        }
        if (highestAttackAlly == null) {
            return false;
        }
        commonFunctions.applyTemporaryMaxHealthPercent(highestAttackAlly, 0.5D, 10, currentTick);
        return true;
    }
}
