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

public final class strider implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "热浪冲击";
    private static final String PASSIVE_TWO_NAME = "诡异菌钓竿";
    private static final int ACTIVE_COOLDOWN_TICKS = 8 * 20;
    private static final int STARUP_SECONDS = 6;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();

    public strider(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        caster.extinguish();
        caster.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 40, 0));
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        float base = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        int hit = 0;
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive() || caster.squaredDistanceTo(enemy) > 25.0D) {
                continue;
            }
            if (enemy.getEntityWorld() instanceof ServerWorld world) {
                enemy.damage(world, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, base * 1.1F));
            }
            enemy.setOnFireFor(3);
            hit++;
        }
        if (hit == 0) {
            return false;
        }
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        if (target.isOnFire()) {
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, 0));
        }
        return false;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        caster.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, STARUP_SECONDS * 20, 1));
        commonFunctions.applyAttackSpeedBuffPercent(caster, 0.5D, STARUP_SECONDS);
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
