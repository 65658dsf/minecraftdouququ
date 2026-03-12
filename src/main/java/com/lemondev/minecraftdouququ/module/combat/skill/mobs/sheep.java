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
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public final class sheep {
    private static final String ACTIVE_SKILL_NAME = "羊毛护盾";
    private static final String PASSIVE_HIT_NAME = "静电绒毛";
    private static final String PASSIVE_STARUP_NAME = "彩虹变色";
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();

    public sheep(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        LivingEntity lowest = findLowestHealth(allies);
        if (lowest == null) {
            return false;
        }
        commonFunctions.applyTemporaryMaxHealthPercent(lowest, 0.15D, 5, currentTick);
        nextCastTick.put(caster.getUuid(), currentTick + 12L * 20L);
        broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    public boolean onHitByMelee(MinecraftServer server, LivingEntity caster, LivingEntity attacker) {
        if (attacker == null || !attacker.isAlive()) {
            return false;
        }
        if (attacker.getRandom().nextFloat() >= 0.15F) {
            return false;
        }
        attacker.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, 20, 1));
        return true;
    }

    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies) {
        if (allies.isEmpty()) {
            return false;
        }
        int roll = Math.abs(allies.get(0).getRandom().nextInt()) % 3;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            if (roll == 0) {
                ally.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 6 * 20, 0));
            } else if (roll == 1) {
                ally.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 6 * 20, 0));
            } else {
                ally.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 6 * 20, 0));
            }
        }
        broadcast(server, caster, PASSIVE_STARUP_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }

    private LivingEntity findLowestHealth(List<LivingEntity> allies) {
        LivingEntity best = null;
        double bestRatio = Double.MAX_VALUE;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            double ratio = ally.getHealth() / Math.max(1.0D, ally.getMaxHealth());
            if (ratio < bestRatio) {
                bestRatio = ratio;
                best = ally;
            }
        }
        return best;
    }

    private void broadcast(MinecraftServer server, LivingEntity caster, String skillName, Formatting color) {
        String casterName = caster.getType().getName().getString();
        server.getPlayerManager().broadcast(Text.literal(casterName + " 释放了技能【" + skillName + "】").formatted(color), false);
    }
}
