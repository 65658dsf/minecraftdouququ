package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;

public interface mob_skill_unit {
    default void tickPassive(LivingEntity caster, long currentTick) {
    }

    default boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        return false;
    }

    default boolean beforePhysicalDamage(
            MinecraftServer server,
            LivingEntity target,
            LivingEntity attacker,
            float incomingDamage,
            List<LivingEntity> allies,
            long currentTick
    ) {
        return false;
    }

    default boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        return false;
    }

    default void onAllySkillCast(MinecraftServer server, LivingEntity allyCaster, LivingEntity allyTarget, List<LivingEntity> allies, long currentTick) {
    }
}
