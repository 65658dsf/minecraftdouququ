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

public final class bzgh implements mob_skill_handler {
    private static final int ACTIVE_TICKS = 3 * 20;
    private static final int COOLDOWN_TICKS = 5 * 20;
    private static final double RANGE = 2.0D;
    private static final double RANGE_SQUARED = RANGE * RANGE;
    private final Map<UUID, Long> activeUntil = new HashMap<>();
    private final Map<UUID, Long> cooldownUntil = new HashMap<>();

    @Override
    public boolean onTick(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity caster,
            List<LivingEntity> allies,
            List<LivingEntity> enemies,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        UUID id = caster.getUuid();
        long cooldownEnd = cooldownUntil.getOrDefault(id, 0L);
        if (currentTick < cooldownEnd) {
            return false;
        }
        long activeEnd = activeUntil.getOrDefault(id, 0L);
        if (activeEnd == 0L) {
            activeEnd = currentTick + ACTIVE_TICKS;
            activeUntil.put(id, activeEnd);
            spawnRangeRing(caster);
        }
        if (currentTick >= activeEnd) {
            activeUntil.remove(id);
            cooldownUntil.put(id, currentTick + COOLDOWN_TICKS);
            return false;
        }
        if (currentTick % 4L == 0L) {
            spawnRangeRing(caster);
        }
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            if (caster.squaredDistanceTo(enemy) > RANGE_SQUARED) {
                continue;
            }
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 25, 0));
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 25, 0));
        }
        return false;
    }

    private void spawnRangeRing(LivingEntity caster) {
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return;
        }
        int points = 24;
        double y = caster.getY() + 0.1D;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points;
            double px = caster.getX() + Math.cos(angle) * RANGE;
            double pz = caster.getZ() + Math.sin(angle) * RANGE;
            world.spawnParticles(ParticleTypes.HAPPY_VILLAGER, px, y, pz, 1, 0.02D, 0.02D, 0.02D, 0.0D);
        }
    }
}
