package com.lemondev.minecraftdouququ.module.combat.attribute;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;

public final class HealthPoint {
    private static final Map<UUID, TimedBuff> BUFFS = new HashMap<>();

    private HealthPoint() {
    }

    public static void applyTemporaryMaxHealthPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        if (!target.isAlive() || seconds <= 0 || percent == 0.0D) {
            return;
        }
        var attr = target.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (attr == null) {
            return;
        }
        TimedBuff old = BUFFS.remove(target.getUuid());
        if (old != null) {
            var oldAttr = old.target().getAttributeInstance(EntityAttributes.MAX_HEALTH);
            if (oldAttr != null) {
                oldAttr.setBaseValue(old.originBase());
            }
        }
        double origin = attr.getBaseValue();
        double total = attr.getValue();
        double buffDelta = total * percent;
        attr.setBaseValue(origin + buffDelta);
        BUFFS.put(target.getUuid(), new TimedBuff(target, origin, currentTick + (long) seconds * 20L));
        clampCurrentToMax(target);
    }

    public static void tick(long currentTick) {
        Iterator<Map.Entry<UUID, TimedBuff>> iterator = BUFFS.entrySet().iterator();
        while (iterator.hasNext()) {
            TimedBuff buff = iterator.next().getValue();
            if (buff.target().isAlive() && currentTick < buff.endTick()) {
                continue;
            }
            var attr = buff.target().getAttributeInstance(EntityAttributes.MAX_HEALTH);
            if (attr != null) {
                attr.setBaseValue(buff.originBase());
            }
            clampCurrentToMax(buff.target());
            iterator.remove();
        }
    }

    public static void setBase(LivingEntity entity, double value) {
        var attr = entity.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (attr != null) {
            attr.setBaseValue(value);
        }
    }

    public static void clampCurrentToMax(LivingEntity entity) {
        double max = entity.getMaxHealth();
        if (entity.getHealth() > max) {
            entity.setHealth((float) max);
        }
    }

    public static void keepRatioAfterMaxChange(LivingEntity entity, double oldMax, double oldHealth) {
        double newMax = entity.getMaxHealth();
        double ratio = oldMax > 0.0D ? oldHealth / oldMax : 1.0D;
        double nextHealth = Math.max(1.0D, Math.min(newMax, newMax * ratio));
        entity.setHealth((float) nextHealth);
    }

    private record TimedBuff(
            LivingEntity target,
            double originBase,
            long endTick
    ) {
    }
}
