package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

@SuppressWarnings("unused")
public final class armadillo implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "滚壳撞击";
    private static final String PASSIVE_ONE_NAME = "鳞甲";
    private static final String PASSIVE_TWO_NAME = "狼铠赠礼";
    private static final int ACTIVE_COOLDOWN_TICKS = 9 * 20;
    private static final int SHIELD_SECONDS = 10;
    private static final double SHIELD_PERCENT = 0.5D;
    private static final double DAMAGE_REDUCTION = 0.2D;
    private static final double KNOCKBACK_STRENGTH = 1.1D;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();

    public armadillo(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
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
        var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        float baseDamage = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        if (enemy.getEntityWorld() instanceof ServerWorld enemyWorld) {
            enemy.damage(enemyWorld, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, baseDamage));
        }
        Vec3d knockVec = new Vec3d(enemy.getX() - caster.getX(), 0.0D, enemy.getZ() - caster.getZ()).normalize().multiply(KNOCKBACK_STRENGTH);
        enemy.setVelocity(enemy.getVelocity().add(knockVec.x, 0.25D, knockVec.z));
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        if (!(target.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }
        float reduced = Math.max(0.0F, incomingDamage * (float) (1.0D - DAMAGE_REDUCTION));
        if (reduced > 0.0F) {
            target.damage(world, attacker.getDamageSources().mobAttack(attacker), mob_skill_utils.withStarCoefficient(attacker, reduced));
        }
        return true;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        LivingEntity highestAttackAlly = null;
        double highestAttack = Double.NEGATIVE_INFINITY;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            var attackAttr = ally.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            double attack = attackAttr != null ? attackAttr.getValue() : 1.0D;
            if (attack > highestAttack) {
                highestAttack = attack;
                highestAttackAlly = ally;
            }
        }
        if (highestAttackAlly == null) {
            return false;
        }
        commonFunctions.applyTemporaryMaxHealthPercent(highestAttackAlly, SHIELD_PERCENT, SHIELD_SECONDS, currentTick);
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
