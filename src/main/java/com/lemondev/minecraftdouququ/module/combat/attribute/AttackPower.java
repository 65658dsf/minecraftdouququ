package com.lemondev.minecraftdouququ.module.combat.attribute;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;

public final class AttackPower {
    private static final Map<UUID, TimedBuff> BUFFS = new HashMap<>();
    private static final Map<UUID, Double> VIRTUAL_BASE = new HashMap<>();

    private AttackPower() {
    }

    public static void applyBuffPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        if (!target.isAlive() || seconds <= 0 || percent == 0.0D) {
            return;
        }
        var attr = target.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        TimedBuff old = BUFFS.remove(target.getUuid());
        if (old != null) {
            var oldAttr = old.target().getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            if (oldAttr != null) {
                oldAttr.setBaseValue(old.originBase());
            } else {
                VIRTUAL_BASE.put(old.target().getUuid(), old.originBase());
            }
        }
        double origin = attr != null ? attr.getBaseValue() : VIRTUAL_BASE.getOrDefault(target.getUuid(), 1.0D);
        double total = attr != null ? attr.getValue() : VIRTUAL_BASE.getOrDefault(target.getUuid(), origin);
        double buffDelta = total * percent;
        if (attr != null) {
            attr.setBaseValue(origin + buffDelta);
        } else {
            VIRTUAL_BASE.put(target.getUuid(), origin + buffDelta);
        }
        BUFFS.put(target.getUuid(), new TimedBuff(target, origin, currentTick + (long) seconds * 20L));
    }

    public static void tick(long currentTick) {
        Iterator<Map.Entry<UUID, TimedBuff>> iterator = BUFFS.entrySet().iterator();
        while (iterator.hasNext()) {
            TimedBuff buff = iterator.next().getValue();
            if (buff.target().isAlive() && currentTick < buff.endTick()) {
                continue;
            }
            var attr = buff.target().getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            if (attr != null) {
                attr.setBaseValue(buff.originBase());
            } else {
                VIRTUAL_BASE.put(buff.target().getUuid(), buff.originBase());
            }
            iterator.remove();
        }
    }

    public static double read(LivingEntity entity, double fallback) {
        var attr = entity.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        if (attr == null) {
            return VIRTUAL_BASE.getOrDefault(entity.getUuid(), fallback);
        }
        return attr.getValue();
    }

    public static void setBase(LivingEntity entity, double value) {
        var attr = entity.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        if (attr != null) {
            attr.setBaseValue(value);
            return;
        }
        VIRTUAL_BASE.put(entity.getUuid(), value);
    }

    private record TimedBuff(
            LivingEntity target,
            double originBase,
            long endTick
    ) {
    }
}
