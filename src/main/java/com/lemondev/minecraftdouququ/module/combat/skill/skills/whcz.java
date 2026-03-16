package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

public final class whcz implements mob_skill_handler {
    private static final int ACTIVE_COOLDOWN_TICKS = 8 * 20;
    private static final long RETREAT_TICKS = 10L;
    private static final long CHARGE_TICKS = 80L;
    private static final long TRAIL_PERSIST_TICKS = 80L;
    private static final Map<UUID, ChargeState> CHARGE_STATES = new HashMap<>();
    private static final Map<UUID, List<TrailPoint>> TRAILS = new HashMap<>();
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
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
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        if (enemy == null || !enemy.isAlive()) {
            return false;
        }
        Vec3d away = new Vec3d(caster.getX() - enemy.getX(), 0.0D, caster.getZ() - enemy.getZ());
        if (away.lengthSquared() > 1.0E-6D) {
            Vec3d retreat = away.normalize().multiply(0.9D);
            caster.setVelocity(retreat.x, Math.max(caster.getVelocity().y, 0.1D), retreat.z);
        }
        CHARGE_STATES.put(caster.getUuid(), new ChargeState(enemy.getUuid(), currentTick + RETREAT_TICKS, currentTick + CHARGE_TICKS, false));
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        return true;
    }

    public static void tickCharges(MinecraftServer server, long currentTick) {
        Iterator<Map.Entry<UUID, ChargeState>> iterator = CHARGE_STATES.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, ChargeState> entry = iterator.next();
            LivingEntity caster = findLiving(server, entry.getKey());
            if (caster == null || !caster.isAlive()) {
                iterator.remove();
                continue;
            }
            ChargeState state = entry.getValue();
            if (currentTick > state.endTick()) {
                iterator.remove();
                continue;
            }
            LivingEntity target = findLiving(server, state.targetId());
            if (target == null || !target.isAlive()) {
                iterator.remove();
                continue;
            }
            appendTrailPoint(caster, currentTick + TRAIL_PERSIST_TICKS);
            if (currentTick < state.retreatUntilTick()) {
                continue;
            }
            Vec3d toTarget = new Vec3d(target.getX() - caster.getX(), 0.0D, target.getZ() - caster.getZ());
            if (toTarget.lengthSquared() < 1.0E-6D) {
                continue;
            }
            Vec3d dir = toTarget.normalize();
            caster.setVelocity(dir.x * 1.15D, Math.max(caster.getVelocity().y, 0.12D), dir.z * 1.15D);
            spawnChargePathParticles(caster, target);
            if (!state.hitApplied() && caster.squaredDistanceTo(target) <= 4.0D) {
                applyChargeHit(caster, target);
                entry.setValue(new ChargeState(state.targetId(), state.retreatUntilTick(), state.endTick(), true));
            }
        }
        tickTrailParticles(server, currentTick);
    }

    private static void applyChargeHit(LivingEntity caster, LivingEntity enemy) {
        Vec3d knock = new Vec3d(enemy.getX() - caster.getX(), 0.0D, enemy.getZ() - caster.getZ()).normalize().multiply(1.0D);
        enemy.setVelocity(enemy.getVelocity().add(knock.x, 0.2D, knock.z));
        var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        float base = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        if (enemy.getEntityWorld() instanceof ServerWorld world) {
            enemy.damage(world, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, base * 1.2F));
        }
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 4 * 20, 0));
    }

    private static void spawnChargePathParticles(LivingEntity caster, LivingEntity target) {
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return;
        }
        Vec3d from = new Vec3d(caster.getX(), caster.getBodyY(0.4D), caster.getZ());
        Vec3d to = new Vec3d(target.getX(), target.getBodyY(0.4D), target.getZ());
        Vec3d delta = to.subtract(from);
        double length = delta.length();
        if (length < 0.1D) {
            return;
        }
        Vec3d step = delta.normalize().multiply(0.25D);
        int points = Math.min(48, Math.max(1, (int) Math.floor(length / 0.25D)));
        Vec3d pos = from;
        for (int i = 0; i < points; i++) {
            world.spawnParticles(ParticleTypes.HAPPY_VILLAGER, pos.x, pos.y, pos.z, 3, 0.04D, 0.04D, 0.04D, 0.0D);
            pos = pos.add(step);
        }
    }

    private static void appendTrailPoint(LivingEntity caster, long endTick) {
        TRAILS.computeIfAbsent(caster.getUuid(), key -> new ArrayList<>())
                .add(new TrailPoint(caster.getX(), caster.getBodyY(0.35D), caster.getZ(), endTick));
    }

    private static void tickTrailParticles(MinecraftServer server, long currentTick) {
        Iterator<Map.Entry<UUID, List<TrailPoint>>> iterator = TRAILS.entrySet().iterator();
        while (iterator.hasNext()) {
            List<TrailPoint> points = iterator.next().getValue();
            points.removeIf(point -> currentTick > point.endTick());
            if (points.isEmpty()) {
                iterator.remove();
                continue;
            }
            for (TrailPoint point : points) {
                ServerWorld world = findWorldByPoint(server, point);
                if (world == null) {
                    continue;
                }
                world.spawnParticles(ParticleTypes.HAPPY_VILLAGER, point.x(), point.y(), point.z(), 2, 0.05D, 0.03D, 0.05D, 0.0D);
            }
        }
    }

    private static ServerWorld findWorldByPoint(MinecraftServer server, TrailPoint point) {
        for (ServerWorld world : server.getWorlds()) {
            if (world.getWorldBorder().contains(new net.minecraft.util.math.BlockPos((int) point.x(), (int) point.y(), (int) point.z()))) {
                return world;
            }
        }
        return null;
    }

    private static LivingEntity findLiving(MinecraftServer server, UUID targetId) {
        for (ServerWorld world : server.getWorlds()) {
            Entity entity = world.getEntity(targetId);
            if (entity instanceof LivingEntity living) {
                return living;
            }
        }
        return null;
    }

    private record ChargeState(
            UUID targetId,
            long retreatUntilTick,
            long endTick,
            boolean hitApplied
    ) {
    }

    private record TrailPoint(
            double x,
            double y,
            double z,
            long endTick
    ) {
    }
}
