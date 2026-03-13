package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

@SuppressWarnings("unused")
public final class zombie_horse implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "亡骸冲撞";
    private static final String PASSIVE_TWO_NAME = "尸群呼唤";
    private static final int ACTIVE_COOLDOWN_TICKS = 8 * 20;
    private static final int PASSIVE_WAIT_TICKS = 3 * 20;
    private static final int SUMMON_LIFETIME_TICKS = 10 * 20;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Long> lastDamageTick = new HashMap<>();
    private final List<SummonInfo> summoned = new java.util.ArrayList<>();

    public zombie_horse(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        long last = lastDamageTick.getOrDefault(caster.getUuid(), Long.MIN_VALUE);
        if (currentTick - last >= PASSIVE_WAIT_TICKS) {
            caster.heal(caster.getMaxHealth() * 0.02F / 20.0F);
        }
        for (int i = summoned.size() - 1; i >= 0; i--) {
            SummonInfo info = summoned.get(i);
            if (!(caster.getEntityWorld() instanceof ServerWorld) || currentTick > info.expireTick()) {
                if (worldEntity(caster, info.zombieUuid()) instanceof ZombieEntity zombie) {
                    zombie.discard();
                }
                summoned.remove(i);
            }
        }
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        LivingEntity enemy = mob_skill_utils.findNearestEnemy(caster, enemies);
        if (enemy == null) {
            return false;
        }
        Vec3d knock = new Vec3d(enemy.getX() - caster.getX(), 0.0D, enemy.getZ() - caster.getZ()).normalize().multiply(1.0D);
        enemy.setVelocity(enemy.getVelocity().add(knock.x, 0.2D, knock.z));
        var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        float base = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        if (enemy.getEntityWorld() instanceof ServerWorld world) {
            enemy.damage(world, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, base * 1.2F));
        }
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 4 * 20, 0));
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        lastDamageTick.put(target.getUuid(), currentTick);
        return false;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }
        int created = 0;
        for (int i = 0; i < 2; i++) {
            ZombieEntity zombie = EntityType.ZOMBIE.create(world, SpawnReason.EVENT);
            if (zombie == null) {
                continue;
            }
            Vec3d offset = new Vec3d((i == 0 ? 1 : -1) * 1.2D, 0.0D, 0.8D);
            zombie.refreshPositionAndAngles(caster.getX() + offset.x, caster.getY(), caster.getZ() + offset.z, caster.getYaw(), 0.0F);
            var hp = zombie.getAttributeInstance(EntityAttributes.MAX_HEALTH);
            var atk = zombie.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            var speed = zombie.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
            if (hp != null) {
                hp.setBaseValue(caster.getMaxHealth() * 0.3D);
            }
            if (atk != null) {
                var casterAtk = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
                atk.setBaseValue((casterAtk != null ? casterAtk.getValue() : 1.0D) * 0.3D);
            }
            if (speed != null) {
                speed.setBaseValue(Math.max(0.2D, speed.getBaseValue()));
            }
            zombie.setHealth((float) (hp != null ? hp.getBaseValue() : 6.0D));
            world.spawnEntity(zombie);
            long expireTick = currentTick + SUMMON_LIFETIME_TICKS;
            summoned.add(new SummonInfo(zombie.getUuid(), expireTick));
            summon_tracker.register(caster, zombie, expireTick, PASSIVE_TWO_NAME);
            created++;
        }
        if (created == 0) {
            return false;
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }

    private net.minecraft.entity.Entity worldEntity(LivingEntity caster, UUID uuid) {
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return null;
        }
        return world.getEntity(uuid);
    }

    private record SummonInfo(UUID zombieUuid, long expireTick) {
    }
}
