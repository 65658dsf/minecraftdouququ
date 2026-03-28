package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;

public final class jbhh implements mob_skill_handler {
    private static final int TOTEM_SECONDS = 5;
    private final Map<UUID, Long> totemUntil = new HashMap<>();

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
        long totem = totemUntil.getOrDefault(target.getUuid(), 0L);
        if (totem <= currentTick || target.getHealth() > incomingDamage + 1.0E-4F) {
            return false;
        }
        target.setHealth(Math.max(1.0F, target.getMaxHealth() * 0.35F));
        commonFunctions.applyHealPerSecond(target, target.getMaxHealth() * 0.08D, 2, currentTick);
        if (target.getEntityWorld() instanceof ServerWorld world) {
            world.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, target.getX(), target.getBodyY(0.5D), target.getZ(), 30, 0.4D, 0.5D, 0.4D, 0.05D);
        }
        target.playSound(SoundEvents.ITEM_TOTEM_USE, 1.0F, 1.0F);
        totemUntil.remove(target.getUuid());
        return true;
    }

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
        int count = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            totemUntil.put(ally.getUuid(), currentTick + TOTEM_SECONDS * 20L);
            count++;
        }
        return count > 0;
    }
}
