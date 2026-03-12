package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public final class cow {
    private static final String ACTIVE_SKILL_NAME = "牛乳甘霖";
    private static final String PASSIVE_STARUP_NAME = "丰饶恩赐";
    private static final Set<RegistryEntry<StatusEffect>> NEGATIVE_EFFECTS = Set.of(
            StatusEffects.SLOWNESS,
            StatusEffects.MINING_FATIGUE,
            StatusEffects.WEAKNESS,
            StatusEffects.BLINDNESS,
            StatusEffects.POISON,
            StatusEffects.WITHER,
            StatusEffects.NAUSEA,
            StatusEffects.DARKNESS);
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Integer> currentStars = new HashMap<>();

    public cow(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    public void tickPassive(LivingEntity caster) {
        clearNegative(caster);
    }

    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        List<LivingEntity> aliveAllies = new ArrayList<>();
        for (LivingEntity ally : allies) {
            if (ally.isAlive()) {
                aliveAllies.add(ally);
            }
        }
        if (aliveAllies.isEmpty()) {
            return false;
        }
        int star = Math.max(1, currentStars.getOrDefault(caster.getUuid(), 1));
        int cleanedCount = 0;
        int attempts = Math.min(star, aliveAllies.size());
        for (int i = 0; i < attempts; i++) {
            LivingEntity target = aliveAllies.get(caster.getRandom().nextInt(aliveAllies.size()));
            if (clearNegative(target)) {
                cleanedCount++;
            }
        }
        if (cleanedCount == 0) {
            return false;
        }
        nextCastTick.put(caster.getUuid(), currentTick + 10L * 20L);
        broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, long currentTick) {
        int nextStar = Math.min(3, currentStars.getOrDefault(caster.getUuid(), 1) + 1);
        currentStars.put(caster.getUuid(), nextStar);
        boolean hasAny = false;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            clearNegative(ally);
            commonFunctions.applyHealPerSecond(ally, ally.getMaxHealth() * 0.03D, 5, currentTick);
            hasAny = true;
        }
        if (!hasAny) {
            return false;
        }
        broadcast(server, caster, PASSIVE_STARUP_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }

    private boolean clearNegative(LivingEntity entity) {
        boolean cleaned = false;
        for (RegistryEntry<StatusEffect> effect : NEGATIVE_EFFECTS) {
            if (entity.removeStatusEffect(effect)) {
                cleaned = true;
            }
        }
        if (entity.isOnFire()) {
            entity.extinguish();
            cleaned = true;
        }
        return cleaned;
    }

    private void broadcast(MinecraftServer server, LivingEntity caster, String skillName, Formatting color) {
        String casterName = caster.getType().getName().getString();
        server.getPlayerManager().broadcast(Text.literal(casterName + " 释放了技能【" + skillName + "】").formatted(color), false);
    }
}
