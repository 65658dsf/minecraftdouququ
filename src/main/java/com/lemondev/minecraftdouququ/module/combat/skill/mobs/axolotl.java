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

public final class axolotl implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "水流啮咬";
    private static final String PASSIVE_TWO_NAME = "捕食者本能";
    private static final int ACTIVE_COOLDOWN_TICKS = 8 * 20;
    private static final int PASSIVE_COOLDOWN_TICKS = 12 * 20;
    private static final int STARUP_SECONDS = 8;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Long> nextPassiveTick = new HashMap<>();

    public axolotl(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        caster.removeStatusEffect(StatusEffects.POISON);
        caster.removeStatusEffect(StatusEffects.WITHER);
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
            enemy.damage(world, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, damage * 1.2F));
        }
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 0));
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        if (target.getHealth() > target.getMaxHealth() * 0.4F) {
            return false;
        }
        long nextPassive = nextPassiveTick.getOrDefault(target.getUuid(), 0L);
        if (currentTick < nextPassive) {
            return false;
        }
        target.heal(target.getMaxHealth() * 0.3F);
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 40, 0));
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 40, 2));
        nextPassiveTick.put(target.getUuid(), currentTick + PASSIVE_COOLDOWN_TICKS);
        return true;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        int count = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            commonFunctions.applyAttackBuffPercent(ally, 0.2D, STARUP_SECONDS, currentTick);
            count++;
        }
        if (count == 0) {
            return false;
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
