package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.runtime.CombatRuntime;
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
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

@SuppressWarnings("unused")
public final class skeleton_horse implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "雷击陷阱";
    private static final String PASSIVE_TWO_NAME = "四骑士降临";
    private static final int ACTIVE_COOLDOWN_TICKS = 12 * 20;
    private static final int SUMMON_DURATION_TICKS = 5 * 20;
    private static final int TRAP_SIDE = 5;
    private static final int TRAP_DURATION_TICKS = 6 * 20;
    private static final double TRAP_DAMAGE_FACTOR = 0.5D * 1.25D;
    private static final double DODGE_CHANCE = 0.15D;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final java.util.List<SummonInfo> summons = new java.util.ArrayList<>();
    private final java.util.List<TrapInfo> traps = new java.util.ArrayList<>();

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
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return;
        }
        for (int i = traps.size() - 1; i >= 0; i--) {
            TrapInfo trap = traps.get(i);
            if (currentTick > trap.expireTick()) {
                traps.remove(i);
                continue;
            }
            renderTrapCircle(world, trap.pos());
            LivingEntity hitEnemy = findEnemyOnTrap(caster, world, trap.pos());
            if (hitEnemy == null) {
                continue;
            }
            int star = Math.max(1, CombatRuntime.get().getEntityStar(caster.getUuid()));
            var attack = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            double baseDamage = attack != null ? attack.getBaseValue() : 1.0D;
            float trapDamage = (float) (star * TRAP_DAMAGE_FACTOR * baseDamage);
            hitEnemy.damage(world, caster.getDamageSources().magic(), Math.max(1.0F, trapDamage));
            hitEnemy.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 16, 10));
            hitEnemy.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 16, 2));
            traps.remove(i);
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
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }
        BlockPos center = caster.getBlockPos();
        int radius = TRAP_SIDE / 2;
        int ox = caster.getRandom().nextInt(TRAP_SIDE) - radius;
        int oz = caster.getRandom().nextInt(TRAP_SIDE) - radius;
        BlockPos selected = new BlockPos(center.getX() + ox, center.getY(), center.getZ() + oz);
        long expireTick = currentTick + TRAP_DURATION_TICKS;
        traps.add(new TrapInfo(selected, expireTick));
        renderTrapCircle(world, selected);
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

    private record TrapInfo(BlockPos pos, long expireTick) {
    }

    private void renderTrapCircle(ServerWorld world, BlockPos pos) {
        double cx = pos.getX() + 0.5D;
        double cy = pos.getY() + 0.1D;
        double cz = pos.getZ() + 0.5D;
        for (int i = 0; i < 12; i++) {
            double angle = (Math.PI * 2.0D * i) / 12.0D;
            double px = cx + Math.cos(angle) * 0.5D;
            double pz = cz + Math.sin(angle) * 0.5D;
            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, px, cy, pz, 1, 0.0D, 0.02D, 0.0D, 0.0D);
        }
    }

    private LivingEntity findEnemyOnTrap(LivingEntity caster, ServerWorld world, BlockPos pos) {
        double cx = pos.getX() + 0.5D;
        double cz = pos.getZ() + 0.5D;
        for (var entity : world.iterateEntities()) {
            if (!(entity instanceof LivingEntity living) || !living.isAlive() || living == caster) {
                continue;
            }
            if (!CombatRuntime.get().areHostile(caster, living)) {
                continue;
            }
            if (Math.abs(living.getX() - cx) > 0.5D || Math.abs(living.getZ() - cz) > 0.5D) {
                continue;
            }
            if (Math.abs(living.getY() - pos.getY()) > 1.2D) {
                continue;
            }
            return living;
        }
        return null;
    }
}
