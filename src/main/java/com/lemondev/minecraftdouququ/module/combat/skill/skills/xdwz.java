package com.lemondev.minecraftdouququ.module.combat.skill.skills;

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

public final class xdwz implements mob_skill_handler {
    private static final long HEAL_INTERVAL_TICKS = 20L;
    private static final Map<UUID, Long> STEALTH_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> LAST_HEAL_TICK = new HashMap<>();
    private static final Map<UUID, Double> ORIGINAL_MOVE_SPEED = new HashMap<>();

    public static void enterStealth(LivingEntity caster, int seconds, long currentTick) {
        if (!caster.isAlive() || seconds <= 0) {
            return;
        }
        caster.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, seconds * 20, 0));
        STEALTH_UNTIL.put(caster.getUuid(), currentTick + seconds * 20L);
        LAST_HEAL_TICK.put(caster.getUuid(), currentTick);
        applyMoveSpeedBuff(caster);
    }

    public static boolean isStealthing(LivingEntity entity, long currentTick) {
        Long endTick = STEALTH_UNTIL.get(entity.getUuid());
        if (endTick == null) {
            restoreMoveSpeed(entity);
            LAST_HEAL_TICK.remove(entity.getUuid());
            return false;
        }
        if (!entity.isAlive() || currentTick > endTick || !entity.hasStatusEffect(StatusEffects.INVISIBILITY)) {
            breakStealth(entity);
            return false;
        }
        return true;
    }

    public static boolean isUntargetableForStealth(LivingEntity entity, long currentTick) {
        return isStealthing(entity, currentTick);
    }

    public static float consumeStealthAttackBonus(LivingEntity attacker, long currentTick, float baseDamage) {
        if (!isStealthing(attacker, currentTick)) {
            return baseDamage;
        }
        float boosted = baseDamage * 1.5F;
        breakStealth(attacker);
        return boosted;
    }

    public static void breakStealth(LivingEntity entity) {
        STEALTH_UNTIL.remove(entity.getUuid());
        LAST_HEAL_TICK.remove(entity.getUuid());
        restoreMoveSpeed(entity);
        entity.removeStatusEffect(StatusEffects.INVISIBILITY);
    }

    @Override
    public boolean onTick(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity caster,
            List<LivingEntity> allies,
            List<LivingEntity> enemies,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        if (!isStealthing(caster, currentTick)) {
            return false;
        }
        applyMoveSpeedBuff(caster);
        long lastHealTick = LAST_HEAL_TICK.getOrDefault(caster.getUuid(), currentTick);
        if (currentTick - lastHealTick >= HEAL_INTERVAL_TICKS) {
            caster.heal(caster.getMaxHealth() * 0.1F);
            LAST_HEAL_TICK.put(caster.getUuid(), currentTick);
        }
        return false;
    }

    @Override
    public boolean onBeforePhysicalDamage(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity target,
            LivingEntity attacker,
            float incomingDamage,
            List<LivingEntity> allies,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        if (isStealthing(target, currentTick)) {
            breakStealth(target);
        }
        return false;
    }

    private static void applyMoveSpeedBuff(LivingEntity entity) {
        if (ORIGINAL_MOVE_SPEED.containsKey(entity.getUuid())) {
            return;
        }
        var moveSpeed = entity.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (moveSpeed == null) {
            return;
        }
        double original = moveSpeed.getBaseValue();
        moveSpeed.setBaseValue(original * 1.1D);
        ORIGINAL_MOVE_SPEED.put(entity.getUuid(), original);
    }

    private static void restoreMoveSpeed(LivingEntity entity) {
        Double original = ORIGINAL_MOVE_SPEED.remove(entity.getUuid());
        if (original == null) {
            return;
        }
        var moveSpeed = entity.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (moveSpeed != null) {
            moveSpeed.setBaseValue(original);
        }
    }
}
