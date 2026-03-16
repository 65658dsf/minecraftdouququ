package com.lemondev.minecraftdouququ.module.combat.attribute;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;

public final class AttackSpeed {
    private static final Map<UUID, TimedBuff> BUFFS = new HashMap<>();

    private AttackSpeed() {
    }

    public static void applyBuffPercent(LivingEntity target, double percent, int seconds, long currentTick) {
        if (!target.isAlive() || seconds <= 0 || percent == 0.0D) {
            return;
        }
        BUFFS.put(target.getUuid(), new TimedBuff(percent, currentTick + (long) seconds * 20L));
    }

    public static double getBuffPercent(UUID target, long currentTick) {
        TimedBuff buff = BUFFS.get(target);
        if (buff == null) {
            return 0.0D;
        }
        if (currentTick > buff.endTick()) {
            BUFFS.remove(target);
            return 0.0D;
        }
        return buff.value();
    }

    public static void tick(long currentTick) {
        Iterator<Map.Entry<UUID, TimedBuff>> iterator = BUFFS.entrySet().iterator();
        while (iterator.hasNext()) {
            TimedBuff buff = iterator.next().getValue();
            if (currentTick > buff.endTick()) {
                iterator.remove();
            }
        }
    }

    private record TimedBuff(
            double value,
            long endTick
    ) {
    }
}
