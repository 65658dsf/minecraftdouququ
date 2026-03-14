package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public final class jsph implements mob_skill_handler {
    private static final double SHOULDER_BUFF = 0.1D;
    private static final long REBIND_COOLDOWN_TICKS = 3L * 20L;
    private static final Map<UUID, UUID> GLOBAL_SHOULDER_BOUND = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> GLOBAL_REBIND_COOLDOWN = new ConcurrentHashMap<>();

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
        long cooldownEnd = GLOBAL_REBIND_COOLDOWN.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < cooldownEnd) {
            restoreGravity(caster);
            return false;
        }
        bindHighestAttackAlly(caster, allies);
        UUID hostId = GLOBAL_SHOULDER_BOUND.get(caster.getUuid());
        if (hostId == null) {
            restoreGravity(caster);
            return false;
        }
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }
        var host = world.getEntity(hostId);
        if (!(host instanceof LivingEntity hostLiving) || !hostLiving.isAlive()) {
            GLOBAL_SHOULDER_BOUND.remove(caster.getUuid());
            GLOBAL_REBIND_COOLDOWN.put(caster.getUuid(), currentTick + REBIND_COOLDOWN_TICKS);
            restoreGravity(caster);
            return false;
        }
        moveToShoulder(caster, hostLiving);
        commonFunctions.applyAttackBuffPercent(hostLiving, SHOULDER_BUFF, 1, currentTick);
        hostLiving.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 20, 0));
        return false;
    }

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
        if (!GLOBAL_SHOULDER_BOUND.containsKey(target.getUuid())) {
            return false;
        }
        GLOBAL_SHOULDER_BOUND.remove(target.getUuid());
        GLOBAL_REBIND_COOLDOWN.put(target.getUuid(), currentTick + REBIND_COOLDOWN_TICKS);
        releaseMotion(target);
        return true;
    }

    private void bindHighestAttackAlly(LivingEntity caster, List<LivingEntity> allies) {
        if (GLOBAL_SHOULDER_BOUND.containsKey(caster.getUuid())) {
            return;
        }
        LivingEntity best = null;
        double bestAttack = Double.NEGATIVE_INFINITY;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive() || ally == caster) {
                continue;
            }
            var attackAttr = ally.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            double attack = attackAttr != null ? attackAttr.getValue() : 1.0D;
            if (attack > bestAttack) {
                bestAttack = attack;
                best = ally;
            }
        }
        if (best != null) {
            GLOBAL_SHOULDER_BOUND.put(caster.getUuid(), best.getUuid());
        }
    }

    public static boolean isShoulderBound(LivingEntity entity) {
        return GLOBAL_SHOULDER_BOUND.containsKey(entity.getUuid());
    }

    public static void onHostDamaged(LivingEntity host, long currentTick) {
        UUID hostId = host.getUuid();
        for (Map.Entry<UUID, UUID> entry : GLOBAL_SHOULDER_BOUND.entrySet()) {
            if (!hostId.equals(entry.getValue())) {
                continue;
            }
            UUID parrotId = entry.getKey();
            GLOBAL_SHOULDER_BOUND.remove(parrotId);
            GLOBAL_REBIND_COOLDOWN.put(parrotId, currentTick + REBIND_COOLDOWN_TICKS);
            if (host.getEntityWorld() instanceof ServerWorld world) {
                var entity = world.getEntity(parrotId);
                if (entity instanceof LivingEntity parrot) {
                    releaseMotion(parrot);
                }
            }
        }
    }

    private void moveToShoulder(LivingEntity parrot, LivingEntity host) {
        double sideOffset = (parrot.getUuid().hashCode() & 1) == 0 ? 0.28D : -0.28D;
        double y = host.getY() + host.getHeight() * 0.85D;
        parrot.setNoGravity(true);
        parrot.setVelocity(0.0D, 0.0D, 0.0D);
        parrot.refreshPositionAndAngles(host.getX() + sideOffset, y, host.getZ(), host.getYaw(), parrot.getPitch());
    }

    private static void releaseMotion(LivingEntity entity) {
        entity.setNoGravity(false);
        entity.setVelocity(0.0D, 0.0D, 0.0D);
    }

    private static void restoreGravity(LivingEntity entity) {
        entity.setNoGravity(false);
    }
}
