package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

public final class mooshroom implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "迷之炖菜";
    private static final String PASSIVE_TWO_NAME = "菌丝蔓延";
    private static final int ACTIVE_COOLDOWN_TICKS = 8 * 20;
    private static final int ACTIVE_DURATION_TICKS = 4 * 20;
    private static final int STARUP_DURATION_SECONDS = 6;
    private static final double STARUP_HEAL_PER_SECOND = 0.03D;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();

    public mooshroom(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        LivingEntity target = mob_skill_utils.findLowestHealth(allies);
        if (target == null) {
            return false;
        }
        int roll = Math.abs(caster.getRandom().nextInt()) % 3;
        if (roll == 0) {
            commonFunctions.applyHealPerSecond(target, target.getMaxHealth() * STARUP_HEAL_PER_SECOND, 4, currentTick);
        } else if (roll == 1) {
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, ACTIVE_DURATION_TICKS, 0));
        } else {
            commonFunctions.applyAttackBuffPercent(target, 0.2D, 4, currentTick);
        }
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        if (target.squaredDistanceTo(attacker) <= 9.0D) {
            attacker.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 0));
            attacker.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 20, 0));
        }
        return false;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            commonFunctions.applyHealPerSecond(ally, ally.getMaxHealth() * STARUP_HEAL_PER_SECOND, STARUP_DURATION_SECONDS, currentTick);
        }
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, STARUP_DURATION_SECONDS * 20, 0));
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
