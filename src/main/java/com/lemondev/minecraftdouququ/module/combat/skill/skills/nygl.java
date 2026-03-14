package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.runtime.CombatRuntime;
import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;

public final class nygl implements mob_skill_handler {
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
        List<LivingEntity> aliveAllies = new ArrayList<>();
        for (LivingEntity ally : allies) {
            if (ally.isAlive()) {
                aliveAllies.add(ally);
            }
        }
        if (aliveAllies.isEmpty()) {
            return false;
        }
        int star = Math.max(1, CombatRuntime.get().getEntityStar(caster.getUuid()));
        int attempts = Math.min(star, aliveAllies.size());
        int cleanedCount = 0;
        for (int i = 0; i < attempts; i++) {
            LivingEntity target = aliveAllies.get(caster.getRandom().nextInt(aliveAllies.size()));
            if (mob_skill_utils.clearNegative(target)) {
                cleanedCount++;
            }
        }
        return cleanedCount > 0;
    }
}
