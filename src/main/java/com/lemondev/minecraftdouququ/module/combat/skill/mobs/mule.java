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
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

public final class mule implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "耐力奔袭";
    private static final String PASSIVE_TWO_NAME = "全能运输";
    private static final int ACTIVE_COOLDOWN_TICKS = 10 * 20;
    private static final int ACTIVE_SECONDS = 4;
    private static final int STARUP_SECONDS = 6;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Boolean> baseApplied = new HashMap<>();

    public mule(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        if (baseApplied.getOrDefault(caster.getUuid(), false)) {
            return;
        }
        var maxHealth = caster.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(maxHealth.getBaseValue() * 1.1D);
        }
        caster.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 60, 0));
        baseApplied.put(caster.getUuid(), true);
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        LivingEntity ally = null;
        for (LivingEntity member : allies) {
            if (member.isAlive() && member != caster) {
                ally = member;
                break;
            }
        }
        if (ally == null) {
            return false;
        }
        caster.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, ACTIVE_SECONDS * 20, 1));
        ally.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, ACTIVE_SECONDS * 20, 1));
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
        LivingEntity shieldAlly = mob_skill_utils.findLowestHealth(allies);
        LivingEntity attackAlly = null;
        double highestAttack = Double.NEGATIVE_INFINITY;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive() || ally == shieldAlly) {
                continue;
            }
            var attackAttr = ally.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            double attack = attackAttr != null ? attackAttr.getValue() : 1.0D;
            if (attack > highestAttack) {
                highestAttack = attack;
                attackAlly = ally;
            }
        }
        if (shieldAlly == null || attackAlly == null) {
            return false;
        }
        commonFunctions.applyTemporaryMaxHealthPercent(shieldAlly, 0.25D, STARUP_SECONDS, currentTick);
        commonFunctions.applyAttackBuffPercent(attackAlly, 0.3D, STARUP_SECONDS, currentTick);
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
