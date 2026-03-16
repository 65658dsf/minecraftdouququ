package com.lemondev.minecraftdouququ.module.combat.attribute;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;

public final class DamageTakenAmplifier {
    private static final Map<UUID, Long> BUFF_UNTIL = new HashMap<>();

    private DamageTakenAmplifier() {
    }

    public static void mark(LivingEntity target, long currentTick, int seconds) {
        if (target == null || !target.isAlive()) {
            return;
        }
        int safeSeconds = Math.max(1, seconds);
        BUFF_UNTIL.put(target.getUuid(), currentTick + (long) safeSeconds * 20L);
    }

    public static float apply(LivingEntity target, float damage, long currentTick, double ratio) {
        Long endTick = BUFF_UNTIL.get(target.getUuid());
        if (endTick == null) {
            return damage;
        }
        if (currentTick > endTick) {
            BUFF_UNTIL.remove(target.getUuid());
            return damage;
        }
        return Math.max(0.0F, (float) (damage * ratio));
    }
}
