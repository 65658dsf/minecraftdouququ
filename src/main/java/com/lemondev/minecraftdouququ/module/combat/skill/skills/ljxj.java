package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.runtime.CombatRuntime;
import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

public final class ljxj implements mob_skill_handler {
    private static final int ACTIVE_COOLDOWN_TICKS = 12 * 20;
    private static final int TRAP_SIDE = 5;
    private static final int TRAP_DURATION_TICKS = 6 * 20;
    private static final double TRAP_DAMAGE_FACTOR = 0.5D * 1.25D;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final List<TrapInfo> traps = new ArrayList<>();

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
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return false;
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
        return false;
    }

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
        return true;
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
