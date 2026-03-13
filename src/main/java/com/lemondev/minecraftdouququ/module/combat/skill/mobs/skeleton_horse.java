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
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

public final class skeleton_horse implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "雷击陷阱";
    private static final String PASSIVE_TWO_NAME = "四骑士降临";
    private static final int ACTIVE_COOLDOWN_TICKS = 12 * 20;
    private static final int SUMMON_DURATION_TICKS = 5 * 20;
    private static final double DODGE_CHANCE = 0.15D;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final java.util.List<SummonInfo> summons = new java.util.ArrayList<>();

    public skeleton_horse(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        for (int i = summons.size() - 1; i >= 0; i--) {
            SummonInfo info = summons.get(i);
            if (currentTick <= info.expireTick()) {
                continue;
            }
            if (caster.getEntityWorld() instanceof ServerWorld world) {
                var entity = world.getEntity(info.uuid());
                if (entity != null) {
                    entity.discard();
                }
            }
            summons.remove(i);
        }
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        if (enemies.isEmpty()) {
            return false;
        }
        LivingEntity enemy = enemies.get(Math.abs(caster.getRandom().nextInt()) % enemies.size());
        if (!enemy.isAlive()) {
            return false;
        }
        if (enemy.getEntityWorld() instanceof ServerWorld world) {
            enemy.damage(world, caster.getDamageSources().magic(), 20.0F);
        }
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 16, 10));
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 16, 2));
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        return target.getRandom().nextDouble() < DODGE_CHANCE;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }
        int created = 0;
        for (int i = 0; i < 3; i++) {
            SkeletonEntity skeleton = EntityType.SKELETON.create(world, SpawnReason.EVENT);
            if (skeleton == null) {
                continue;
            }
            Vec3d offset = new Vec3d((i - 1) * 1.2D, 0.0D, 1.0D);
            skeleton.refreshPositionAndAngles(caster.getX() + offset.x, caster.getY(), caster.getZ() + offset.z, caster.getYaw(), 0.0F);
            var atk = skeleton.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            var casterAtk = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            if (atk != null) {
                atk.setBaseValue((casterAtk != null ? casterAtk.getValue() : 1.0D) * 0.2D);
            }
            world.spawnEntity(skeleton);
            long expireTick = currentTick + SUMMON_DURATION_TICKS;
            summons.add(new SummonInfo(skeleton.getUuid(), expireTick));
            summon_tracker.register(caster, skeleton, expireTick, PASSIVE_TWO_NAME);
            created++;
        }
        if (created == 0) {
            return false;
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }

    private record SummonInfo(UUID uuid, long expireTick) {
    }
}
