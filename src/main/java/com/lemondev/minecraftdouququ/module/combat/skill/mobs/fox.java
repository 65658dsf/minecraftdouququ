package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

public final class fox implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "浆果大餐";
    private static final String PASSIVE_TWO_NAME = "精准扑杀";
    private static final int ACTIVE_COOLDOWN_TICKS = 10 * 20;
    private static final int CAMOUFLAGE_TICKS = 2 * 20;
    private static final int STARUP_ROOT_TICKS = 2 * 20;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Long> lastDamagedTick = new HashMap<>();
    private final Map<UUID, Boolean> camouflageReady = new HashMap<>();

    public fox(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        long last = lastDamagedTick.getOrDefault(caster.getUuid(), Long.MIN_VALUE);
        if (currentTick - last >= CAMOUFLAGE_TICKS && !camouflageReady.getOrDefault(caster.getUuid(), false)) {
            caster.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, CAMOUFLAGE_TICKS, 0));
            commonFunctions.applyAttackBuffPercent(caster, 1.0D, 2, currentTick);
            camouflageReady.put(caster.getUuid(), true);
        }
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        boolean healed = false;
        float selfMissing = caster.getMaxHealth() - caster.getHealth();
        if (selfMissing > 0.0F) {
            caster.heal(caster.getMaxHealth() * 0.2F);
            healed = true;
        } else {
            LivingEntity lowest = mob_skill_utils.findLowestHealth(allies);
            if (lowest != null) {
                lowest.heal(lowest.getMaxHealth() * 0.2F);
                healed = true;
            }
        }
        if (!healed) {
            return false;
        }
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        lastDamagedTick.put(target.getUuid(), currentTick);
        camouflageReady.put(target.getUuid(), false);
        return false;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        LivingEntity lowestEnemy = null;
        float lowestHealth = Float.POSITIVE_INFINITY;
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            if (enemy.getHealth() < lowestHealth) {
                lowestHealth = enemy.getHealth();
                lowestEnemy = enemy;
            }
        }
        if (lowestEnemy == null) {
            return false;
        }
        Vec3d dash = new Vec3d(lowestEnemy.getX() - caster.getX(), 0.0D, lowestEnemy.getZ() - caster.getZ()).normalize().multiply(1.0D);
        caster.setVelocity(caster.getVelocity().add(dash.x, 0.25D, dash.z));
        var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        float baseDamage = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        if (lowestEnemy.getEntityWorld() instanceof ServerWorld world) {
            lowestEnemy.damage(world, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, baseDamage * 3.0F));
        }
        lowestEnemy.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, STARUP_ROOT_TICKS, 10));
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
