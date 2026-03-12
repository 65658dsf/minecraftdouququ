package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

public final class rabbit implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "跃动助力";
    private static final String PASSIVE_TWO_NAME = "杀手本能";
    private static final int ACTIVE_COOLDOWN_TICKS = 9 * 20;
    private static final int ACTIVE_DURATION_SECONDS = 4;
    private static final int STARUP_DURATION_SECONDS = 5;
    private static final double DODGE_CHANCE = 0.25D;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();

    public rabbit(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        LivingEntity bestAlly = null;
        double bestAttack = Double.NEGATIVE_INFINITY;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            var attackAttr = ally.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            double attack = attackAttr != null ? attackAttr.getValue() : 1.0D;
            if (attack > bestAttack) {
                bestAttack = attack;
                bestAlly = ally;
            }
        }
        if (bestAlly == null) {
            return false;
        }
        commonFunctions.applyAttackBuffPercent(bestAlly, 0.2D, ACTIVE_DURATION_SECONDS, currentTick);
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
        commonFunctions.applyAttackBuffPercent(caster, 1.0D, STARUP_DURATION_SECONDS, currentTick);
        commonFunctions.applyAttackSpeedBuffPercent(caster, 0.5D, STARUP_DURATION_SECONDS);
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
