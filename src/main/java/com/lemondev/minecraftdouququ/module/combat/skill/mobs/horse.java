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

public final class horse implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "铁蹄冲锋";
    private static final String PASSIVE_TWO_NAME = "人马合一";
    private static final int ACTIVE_COOLDOWN_TICKS = 8 * 20;
    private static final int STARUP_SECONDS = 5;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();

    public horse(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        caster.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 25, 0));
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
        float damage = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        if (enemy.getEntityWorld() instanceof ServerWorld world) {
            enemy.damage(world, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, damage * 1.5F));
        }
        Vec3d knock = new Vec3d(enemy.getX() - caster.getX(), 0.0D, enemy.getZ() - caster.getZ()).normalize().multiply(1.3D);
        enemy.setVelocity(enemy.getVelocity().add(knock.x, 0.3D, knock.z));
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        return false;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        int count = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            ally.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, STARUP_SECONDS * 20, 1));
            commonFunctions.applyAttackBuffPercent(ally, 0.5D, STARUP_SECONDS, currentTick);
            count++;
        }
        if (count == 0) {
            return false;
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
