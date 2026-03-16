package com.lemondev.minecraftdouququ.module.combat.attribute;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;

public final class DefensePower {
    private static final Map<UUID, TimedBuff> BUFFS = new HashMap<>();

    private DefensePower() {
    }

    public static void applyBuffPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        if (!target.isAlive() || seconds <= 0 || percent == 0.0D) {
            return;
        }
        var armorAttr = target.getAttributeInstance(EntityAttributes.ARMOR);
        var toughAttr = target.getAttributeInstance(EntityAttributes.ARMOR_TOUGHNESS);
        if (armorAttr == null && toughAttr == null) {
            return;
        }
        TimedBuff old = BUFFS.remove(target.getUuid());
        if (old != null) {
            var oldArmor = old.target().getAttributeInstance(EntityAttributes.ARMOR);
            if (oldArmor != null) {
                oldArmor.setBaseValue(old.originArmor());
            }
            var oldTough = old.target().getAttributeInstance(EntityAttributes.ARMOR_TOUGHNESS);
            if (oldTough != null) {
                oldTough.setBaseValue(old.originToughness());
            }
        }
        double originArmor = armorAttr != null ? armorAttr.getBaseValue() : 0.0D;
        double originToughness = toughAttr != null ? toughAttr.getBaseValue() : 0.0D;
        if (armorAttr != null) {
            double armorTotal = armorAttr.getValue();
            armorAttr.setBaseValue(originArmor + armorTotal * percent);
        }
        if (toughAttr != null) {
            double toughTotal = toughAttr.getValue();
            toughAttr.setBaseValue(originToughness + toughTotal * percent);
        }
        BUFFS.put(target.getUuid(), new TimedBuff(target, originArmor, originToughness, currentTick + (long) seconds * 20L));
    }

    public static void tick(long currentTick) {
        Iterator<Map.Entry<UUID, TimedBuff>> iterator = BUFFS.entrySet().iterator();
        while (iterator.hasNext()) {
            TimedBuff buff = iterator.next().getValue();
            if (buff.target().isAlive() && currentTick < buff.endTick()) {
                continue;
            }
            var armorAttr = buff.target().getAttributeInstance(EntityAttributes.ARMOR);
            if (armorAttr != null) {
                armorAttr.setBaseValue(buff.originArmor());
            }
            var toughAttr = buff.target().getAttributeInstance(EntityAttributes.ARMOR_TOUGHNESS);
            if (toughAttr != null) {
                toughAttr.setBaseValue(buff.originToughness());
            }
            iterator.remove();
        }
    }

    public static void setBase(LivingEntity entity, double value) {
        var attr = entity.getAttributeInstance(EntityAttributes.ARMOR);
        if (attr != null) {
            attr.setBaseValue(value);
        }
    }

    private record TimedBuff(
            LivingEntity target,
            double originArmor,
            double originToughness,
            long endTick
    ) {
    }
}
