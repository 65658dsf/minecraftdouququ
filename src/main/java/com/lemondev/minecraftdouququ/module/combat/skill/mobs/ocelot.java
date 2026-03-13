package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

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
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

public final class ocelot implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "雨林突袭";
    private static final String PASSIVE_TWO_NAME = "信任建立";
    private static final int ACTIVE_COOLDOWN_TICKS = 8 * 20;
    private static final int BLEED_SECONDS = 3;
    private static final int LINK_SECONDS = 10;
    private static final double MOVE_DODGE_CHANCE = 0.4D;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final List<BleedTask> bleedTasks = new ArrayList<>();

    public ocelot(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        for (int i = bleedTasks.size() - 1; i >= 0; i--) {
            BleedTask task = bleedTasks.get(i);
            if (!task.target().isAlive() || currentTick > task.endTick()) {
                bleedTasks.remove(i);
                continue;
            }
            if (currentTick >= task.nextTick() && task.target().getEntityWorld() instanceof ServerWorld world) {
                task.target().damage(world, task.source().getDamageSources().mobAttack(task.source()), mob_skill_utils.withStarCoefficient(task.source(), task.damagePerSecond()));
                bleedTasks.set(i, task.advance());
            }
        }
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        LivingEntity lowestEnemy = null;
        float lowestHp = Float.POSITIVE_INFINITY;
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            if (enemy.getHealth() < lowestHp) {
                lowestHp = enemy.getHealth();
                lowestEnemy = enemy;
            }
        }
        if (lowestEnemy == null) {
            return false;
        }
        Vec3d dash = new Vec3d(lowestEnemy.getX() - caster.getX(), 0.0D, lowestEnemy.getZ() - caster.getZ()).normalize().multiply(0.8D);
        caster.setVelocity(caster.getVelocity().add(dash.x, 0.2D, dash.z));
        var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        float baseDamage = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        if (lowestEnemy.getEntityWorld() instanceof ServerWorld world) {
            lowestEnemy.damage(world, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, baseDamage * 1.8F));
        }
        bleedTasks.add(new BleedTask(caster, lowestEnemy, baseDamage * 0.5F, currentTick + BLEED_SECONDS * 20L, currentTick + 20L));
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        return target.getVelocity().horizontalLengthSquared() > 0.01D && target.getRandom().nextDouble() < MOVE_DODGE_CHANCE;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        LivingEntity nearestAlly = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive() || ally == caster) {
                continue;
            }
            double distance = caster.squaredDistanceTo(ally);
            if (distance < nearest) {
                nearest = distance;
                nearestAlly = ally;
            }
        }
        if (nearestAlly == null) {
            return false;
        }
        commonFunctions.applyAttackBuffPercent(caster, 0.2D, LINK_SECONDS, currentTick);
        commonFunctions.applyAttackBuffPercent(nearestAlly, 0.2D, LINK_SECONDS, currentTick);
        caster.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, LINK_SECONDS * 20, 0));
        nearestAlly.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, LINK_SECONDS * 20, 0));
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }

    private record BleedTask(LivingEntity source, LivingEntity target, float damagePerSecond, long endTick, long nextTick) {
        private BleedTask advance() {
            return new BleedTask(source, target, damagePerSecond, endTick, nextTick + 20L);
        }
    }
}
