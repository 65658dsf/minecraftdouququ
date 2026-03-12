package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public final class chicken {
    private static final String ACTIVE_SKILL_NAME = "咯咯号令";
    private static final String PASSIVE_DODGE_NAME = "羽落轻盈";
    private static final String PASSIVE_STARUP_NAME = "晨曦报晓";
    private static final int COOLDOWN_TICKS = 8 * 20;
    private static final int EFFECT_TICKS = 3 * 20;
    private static final double RANGE_SQUARED = 8.0D * 8.0D;
    private static final Set<RegistryEntry<net.minecraft.entity.effect.StatusEffect>> NEGATIVE_EFFECTS = Set.of(
            StatusEffects.SLOWNESS,
            StatusEffects.MINING_FATIGUE,
            StatusEffects.DARKNESS,
            StatusEffects.WEAKNESS,
            StatusEffects.BLINDNESS,
            StatusEffects.NAUSEA);
    private final Map<UUID, Long> nextCastTick = new HashMap<>();

    public void tryCast(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return;
        }
        int affected = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive() || ally == caster) {
                continue;
            }
            if (caster.squaredDistanceTo(ally) > RANGE_SQUARED) {
                continue;
            }
            ally.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, EFFECT_TICKS, 0));
            ally.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, EFFECT_TICKS, 0));
            affected++;
        }
        if (affected == 0) {
            return;
        }
        nextCastTick.put(caster.getUuid(), currentTick + COOLDOWN_TICKS);
        String casterName = caster.getType().getName().getString();
        Text message = Text.literal(casterName + " 释放了技能【" + ACTIVE_SKILL_NAME + "】").formatted(Formatting.AQUA);
        server.getPlayerManager().broadcast(message, false);
    }

    public boolean tryDodge(MinecraftServer server, LivingEntity target, LivingEntity attacker) {
        if (target.getRandom().nextFloat() >= 0.2F) {
            return false;
        }
        Text message = Text.literal(target.getType().getName().getString() + " 释放了技能【" + PASSIVE_DODGE_NAME + "】")
                .formatted(Formatting.YELLOW);
        server.getPlayerManager().broadcast(message, false);
        return true;
    }

    public void onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies) {
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            for (RegistryEntry<net.minecraft.entity.effect.StatusEffect> effect : NEGATIVE_EFFECTS) {
                ally.removeStatusEffect(effect);
            }
            float healAmount = ally.getMaxHealth() * 0.15F;
            ally.heal(healAmount);
        }
        Text message = Text.literal(caster.getType().getName().getString() + " 释放了技能【" + PASSIVE_STARUP_NAME + "】")
                .formatted(Formatting.LIGHT_PURPLE);
        server.getPlayerManager().broadcast(message, false);
    }
}
