package com.lemondev.minecraftdouququ.module.combat.skill;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.registry.entry.RegistryEntry;

public final class SkillCommonFunctions {
    private final List<HealOverTimeTask> healTasks = new ArrayList<>();
    private final Map<UUID, TimedAttributeBuff> attackBuffs = new HashMap<>();
    private final Map<UUID, TimedAttributeBuff> defenseBuffs = new HashMap<>();
    private final Map<UUID, TimedAttributeBuff> maxHealthBuffs = new HashMap<>();
    private final Map<UUID, TimedScalarBuff> critChanceBuffs = new HashMap<>();
    private final Map<UUID, TimedScalarBuff> critDamageBuffs = new HashMap<>();

    public void tick(long currentTick) {
        Iterator<HealOverTimeTask> healIterator = healTasks.iterator();
        while (healIterator.hasNext()) {
            HealOverTimeTask task = healIterator.next();
            if (!task.target().isAlive() || currentTick > task.endTick()) {
                healIterator.remove();
                continue;
            }
            if (currentTick >= task.nextHealTick()) {
                task.target().heal(task.healPerSecond());
                task.advance();
            }
        }
        tickTimedBuffs(currentTick, attackBuffs);
        tickTimedBuffs(currentTick, defenseBuffs);
        tickTimedBuffs(currentTick, maxHealthBuffs);
        tickTimedScalars(currentTick, critChanceBuffs);
        tickTimedScalars(currentTick, critDamageBuffs);
    }

    public void applyHealPerSecond(LivingEntity target, double healPerSecond, int seconds, long currentTick) {
        if (!target.isAlive() || healPerSecond <= 0.0D || seconds <= 0) {
            return;
        }
        healTasks.add(new HealOverTimeTask(target, (float) healPerSecond, currentTick + (long) seconds * 20L, currentTick));
    }

    public void applyAttackBuffPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        applyTimedAttributeBuff(target, EntityAttributes.ATTACK_DAMAGE, percent, seconds, currentTick, attackBuffs);
    }

    public void applyDefenseBuffPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        applyTimedAttributeBuff(target, EntityAttributes.ARMOR, percent, seconds, currentTick, defenseBuffs);
    }

    public void applyAttackSpeedBuffPercent(LivingEntity target, double percent, int seconds) {
        if (!target.isAlive()) {
            return;
        }
        int amplifier = Math.max(0, (int) Math.round(percent * 4.0D));
        target.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.HASTE, seconds * 20, amplifier));
    }

    public void applyTemporaryMaxHealthPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        applyTimedAttributeBuff(target, EntityAttributes.MAX_HEALTH, percent, seconds, currentTick, maxHealthBuffs);
        double max = target.getMaxHealth();
        if (target.getHealth() > max) {
            target.setHealth((float) max);
        }
    }

    public void applyCritChanceBuffPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        applyTimedScalar(target, percent, seconds, currentTick, critChanceBuffs);
    }

    public void applyCritDamageBuffPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        applyTimedScalar(target, percent, seconds, currentTick, critDamageBuffs);
    }

    public double getCritChanceBuffPercent(UUID target, long currentTick) {
        TimedScalarBuff buff = critChanceBuffs.get(target);
        if (buff == null) {
            return 0.0D;
        }
        if (currentTick > buff.endTick()) {
            critChanceBuffs.remove(target);
            return 0.0D;
        }
        return buff.value();
    }

    public double getCritDamageBuffPercent(UUID target, long currentTick) {
        TimedScalarBuff buff = critDamageBuffs.get(target);
        if (buff == null) {
            return 0.0D;
        }
        if (currentTick > buff.endTick()) {
            critDamageBuffs.remove(target);
            return 0.0D;
        }
        return buff.value();
    }

    private void applyTimedAttributeBuff(
            LivingEntity target,
            RegistryEntry<EntityAttribute> attribute,
            double percent,
            int seconds,
            long currentTick,
            Map<UUID, TimedAttributeBuff> registry
    ) {
        if (!target.isAlive() || seconds <= 0 || percent == 0.0D) {
            return;
        }
        var attr = target.getAttributeInstance(attribute);
        if (attr == null) {
            return;
        }
        TimedAttributeBuff oldBuff = registry.remove(target.getUuid());
        if (oldBuff != null) {
            var oldAttr = oldBuff.target().getAttributeInstance(oldBuff.attribute());
            if (oldAttr != null) {
                oldAttr.setBaseValue(oldBuff.originBase());
            }
        }
        double origin = attr.getBaseValue();
        double boosted = origin * (1.0D + percent);
        attr.setBaseValue(boosted);
        registry.put(target.getUuid(), new TimedAttributeBuff(target, attribute, origin, currentTick + (long) seconds * 20L));
    }

    private void tickTimedBuffs(long currentTick, Map<UUID, TimedAttributeBuff> registry) {
        Iterator<Map.Entry<UUID, TimedAttributeBuff>> iterator = registry.entrySet().iterator();
        while (iterator.hasNext()) {
            TimedAttributeBuff buff = iterator.next().getValue();
            if (!buff.target().isAlive() || currentTick < buff.endTick()) {
                continue;
            }
            var attr = buff.target().getAttributeInstance(buff.attribute());
            if (attr != null) {
                attr.setBaseValue(buff.originBase());
            }
            iterator.remove();
        }
    }

    private void applyTimedScalar(LivingEntity target, double percent, int seconds, long currentTick, Map<UUID, TimedScalarBuff> registry) {
        if (!target.isAlive() || seconds <= 0 || percent == 0.0D) {
            return;
        }
        registry.put(target.getUuid(), new TimedScalarBuff(percent, currentTick + (long) seconds * 20L));
    }

    private void tickTimedScalars(long currentTick, Map<UUID, TimedScalarBuff> registry) {
        Iterator<Map.Entry<UUID, TimedScalarBuff>> iterator = registry.entrySet().iterator();
        while (iterator.hasNext()) {
            TimedScalarBuff buff = iterator.next().getValue();
            if (currentTick > buff.endTick()) {
                iterator.remove();
            }
        }
    }

    private static final class HealOverTimeTask {
        private final LivingEntity target;
        private final float healPerSecond;
        private final long endTick;
        private long nextHealTick;

        private HealOverTimeTask(LivingEntity target, float healPerSecond, long endTick, long currentTick) {
            this.target = target;
            this.healPerSecond = healPerSecond;
            this.endTick = endTick;
            this.nextHealTick = currentTick + 20L;
        }

        private LivingEntity target() {
            return target;
        }

        private float healPerSecond() {
            return healPerSecond;
        }

        private long endTick() {
            return endTick;
        }

        private long nextHealTick() {
            return nextHealTick;
        }

        private void advance() {
            nextHealTick += 20L;
        }
    }

    private record TimedAttributeBuff(
            LivingEntity target,
            RegistryEntry<EntityAttribute> attribute,
            double originBase,
            long endTick
    ) {
    }

    private record TimedScalarBuff(
            double value,
            long endTick
    ) {
    }
}
