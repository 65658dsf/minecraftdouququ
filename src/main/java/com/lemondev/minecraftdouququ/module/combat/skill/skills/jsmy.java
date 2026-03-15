package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.runtime.CombatRuntime;
import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public final class jsmy implements mob_skill_handler {
    private static final int DURATION_TICKS = 6 * 20;
    private static final int HEAL_DAMAGE_INTERVAL_TICKS = 20;
    private static final double RANGE = 3.0D;
    private static final double RANGE_SQUARED = RANGE * RANGE;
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
        AURAS.put(UUID.randomUUID(), new AuraState(caster.getUuid(), currentTick + DURATION_TICKS, currentTick));
        return true;
    }

    public static void tickAuras(MinecraftServer server, long currentTick) {
        for (Map.Entry<UUID, AuraState> entry : AURAS.entrySet()) {
            AuraState aura = entry.getValue();
            if (currentTick >= aura.endTick()) {
                AURAS.remove(entry.getKey());
                continue;
            }
            LivingEntity caster = findCaster(server, aura.casterUuid());
            if (caster == null || !caster.isAlive() || !(caster.getEntityWorld() instanceof ServerWorld world)) {
                AURAS.remove(entry.getKey());
                continue;
            }
            if (currentTick % 4L == 0L) {
                spawnPurpleRing(world, caster);
            }
            if (currentTick < aura.nextTick()) {
                continue;
            }
            aura.setNextTick(currentTick + HEAL_DAMAGE_INTERVAL_TICKS);
            var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            float damagePerSecond = (float) Math.max(1.0D, (attackAttr != null ? attackAttr.getValue() : 1.0D) * 0.3D);
            float healPerSecond = caster.getMaxHealth() * 0.2F;
            for (LivingEntity entity : world.getEntitiesByClass(LivingEntity.class, caster.getBoundingBox().expand(RANGE), living -> living.isAlive())) {
                if (caster.squaredDistanceTo(entity) > RANGE_SQUARED) {
                    continue;
                }
                if (CombatRuntime.get().areHostile(caster, entity)) {
                    entity.damage(world, caster.getDamageSources().magic(), damagePerSecond);
                    continue;
                }
                entity.heal(healPerSecond);
            }
        }
    }

    private static void spawnPurpleRing(ServerWorld world, LivingEntity caster) {
        int points = 36;
        double y = caster.getY() + 0.12D;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points;
            double px = caster.getX() + Math.cos(angle) * RANGE;
            double pz = caster.getZ() + Math.sin(angle) * RANGE;
            world.spawnParticles(ParticleTypes.PORTAL, px, y, pz, 1, 0.01D, 0.01D, 0.01D, 0.0D);
        }
    }

    private static LivingEntity findCaster(MinecraftServer server, UUID casterUuid) {
        for (ServerWorld world : server.getWorlds()) {
            var entity = world.getEntity(casterUuid);
            if (entity instanceof LivingEntity living) {
                return living;
            }
        }
        return null;
    }

    private static final class AuraState {
        private final UUID casterUuid;
        private final long endTick;
        private long nextTick;

        private AuraState(UUID casterUuid, long endTick, long nextTick) {
            this.casterUuid = casterUuid;
            this.endTick = endTick;
            this.nextTick = nextTick;
        }

        private UUID casterUuid() {
            return casterUuid;
        }

        private long endTick() {
            return endTick;
        }

        private long nextTick() {
            return nextTick;
        }

        private void setNextTick(long tick) {
            this.nextTick = tick;
        }
    }
}
