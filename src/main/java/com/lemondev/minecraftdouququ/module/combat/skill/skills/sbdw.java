package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;

public final class sbdw implements mob_skill_handler {
    private static final Map<UUID, Long> DAMAGE_TAKEN_UP_UNTIL = new HashMap<>();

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
        int seconds = mob_skill_utils.extractSeconds(effectText, 4);
        DAMAGE_TAKEN_UP_UNTIL.put(enemy.getUuid(), currentTick + (long) seconds * 20L);
        return true;
    }

    public static float applyDamageTakenAmplifier(LivingEntity target, float damage, long currentTick) {
        Long endTick = DAMAGE_TAKEN_UP_UNTIL.get(target.getUuid());
        if (endTick == null) {
            return damage;
        }
        if (currentTick > endTick) {
            DAMAGE_TAKEN_UP_UNTIL.remove(target.getUuid());
            return damage;
        }
        return Math.max(0.0F, damage * 1.2F);
    }
}
