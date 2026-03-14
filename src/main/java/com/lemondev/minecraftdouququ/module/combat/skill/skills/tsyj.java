package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;

public final class tsyj implements mob_skill_handler {
    private static final int DURATION_TICKS = 6 * 20;
    private static final int HEAL_INTERVAL_TICKS = 20;
    private static final double HEAL_RANGE = 5.0D;
    private static final double HEAL_RANGE_SQUARED = HEAL_RANGE * HEAL_RANGE;
    private static final Map<UUID, AuraState> AURAS = new ConcurrentHashMap<>();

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
        Map<UUID, Float> allyHealRatio = new HashMap<>();
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            allyHealRatio.put(ally.getUuid(), ally.getMaxHealth() * 0.08F);
        }
        if (allyHealRatio.isEmpty()) {
            return false;
        }
        UUID auraId = UUID.randomUUID();
        AURAS.put(auraId, new AuraState(
                caster.getEntityWorld().getRegistryKey(),
                caster.getX(),
                caster.getY() + 0.1D,
                caster.getZ(),
                currentTick + DURATION_TICKS,
                currentTick,
                allyHealRatio));
        return true;
    }

    public static void tickAuras(MinecraftServer server, long currentTick) {
        for (Map.Entry<UUID, AuraState> entry : AURAS.entrySet()) {
            AuraState aura = entry.getValue();
            ServerWorld world = server.getWorld(aura.worldKey());
            if (world == null || currentTick >= aura.endTick()) {
                AURAS.remove(entry.getKey());
                continue;
            }
            spawnFrogLightAura(world, aura, currentTick);
            if (currentTick < aura.nextHealTick()) {
                continue;
            }
            aura.setNextHealTick(currentTick + HEAL_INTERVAL_TICKS);
            for (Map.Entry<UUID, Float> healEntry : aura.allyHealRatio().entrySet()) {
                var entity = world.getEntity(healEntry.getKey());
                if (!(entity instanceof LivingEntity ally) || !ally.isAlive()) {
                    continue;
                }
                double dx = ally.getX() - aura.centerX();
                double dz = ally.getZ() - aura.centerZ();
                if (dx * dx + dz * dz > HEAL_RANGE_SQUARED) {
                    continue;
                }
                ally.heal(healEntry.getValue());
            }
        }
    }

    private static void spawnFrogLightAura(ServerWorld world, AuraState aura, long currentTick) {
        double baseAngle = currentTick * 0.12D;
        for (int i = 0; i < 3; i++) {
            double angle = baseAngle + i * (Math.PI * 2.0D / 3.0D);
            double px = aura.centerX() + Math.cos(angle) * 0.35D;
            double pz = aura.centerZ() + Math.sin(angle) * 0.35D;
            world.spawnParticles(ParticleTypes.GLOW, px, aura.centerY() + 0.35D, pz, 1, 0.01D, 0.01D, 0.01D, 0.0D);
        }
        int points = 72;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points;
            double px = aura.centerX() + Math.cos(angle) * HEAL_RANGE;
            double pz = aura.centerZ() + Math.sin(angle) * HEAL_RANGE;
            world.spawnParticles(ParticleTypes.CLOUD, px, aura.centerY() + 0.05D, pz, 2, 0.02D, 0.01D, 0.02D, 0.0D);
        }
    }

    private static final class AuraState {
        private final RegistryKey<World> worldKey;
        private final double centerX;
        private final double centerY;
        private final double centerZ;
        private final long endTick;
        private long nextHealTick;
        private final Map<UUID, Float> allyHealRatio;

        private AuraState(RegistryKey<World> worldKey, double centerX, double centerY, double centerZ, long endTick, long nextHealTick, Map<UUID, Float> allyHealRatio) {
            this.worldKey = worldKey;
            this.centerX = centerX;
            this.centerY = centerY;
            this.centerZ = centerZ;
            this.endTick = endTick;
            this.nextHealTick = nextHealTick;
            this.allyHealRatio = allyHealRatio;
        }

        private RegistryKey<World> worldKey() {
            return worldKey;
        }

        private double centerX() {
            return centerX;
        }

        private double centerY() {
            return centerY;
        }

        private double centerZ() {
            return centerZ;
        }

        private long endTick() {
            return endTick;
        }

        private long nextHealTick() {
            return nextHealTick;
        }

        private void setNextHealTick(long tick) {
            this.nextHealTick = tick;
        }

        private Map<UUID, Float> allyHealRatio() {
            return allyHealRatio;
        }
    }
}
