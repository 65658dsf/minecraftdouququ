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

public final class parrot implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "声带模仿";
    private static final String PASSIVE_TWO_NAME = "派对时间";
    private static final int ACTIVE_COOLDOWN_TICKS = 10 * 20;
    private static final int ACTIVE_CONFUSE_TICKS = 20;
    private static final int PARTY_SECONDS = 5;
    private static final double SHOULDER_BUFF = 0.1D;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, UUID> shoulderBound = new HashMap<>();

    public parrot(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        UUID hostId = shoulderBound.get(caster.getUuid());
        if (hostId == null) {
            return;
        }
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return;
        }
        var host = world.getEntity(hostId);
        if (!(host instanceof LivingEntity hostLiving) || !hostLiving.isAlive()) {
            shoulderBound.remove(caster.getUuid());
            return;
        }
        commonFunctions.applyAttackBuffPercent(hostLiving, SHOULDER_BUFF, 1, currentTick);
        hostLiving.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 20, 0));
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        bindHighestAttackAlly(caster, allies);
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
        var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        float damage = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        if (enemy.getEntityWorld() instanceof ServerWorld world) {
            enemy.damage(world, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, damage));
        }
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, ACTIVE_CONFUSE_TICKS, 0));
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, ACTIVE_CONFUSE_TICKS, 0));
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        shoulderBound.remove(target.getUuid());
        return false;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        int affected = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            commonFunctions.applyAttackSpeedBuffPercent(ally, 0.3D, PARTY_SECONDS);
            ally.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, PARTY_SECONDS * 20, 0));
            affected++;
        }
        if (affected == 0) {
            return false;
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }

    private void bindHighestAttackAlly(LivingEntity caster, List<LivingEntity> allies) {
        if (shoulderBound.containsKey(caster.getUuid())) {
            return;
        }
        LivingEntity best = null;
        double bestAttack = Double.NEGATIVE_INFINITY;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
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
            shoulderBound.put(caster.getUuid(), best.getUuid());
        }
    }
}
