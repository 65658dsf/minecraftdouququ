package com.lemondev.minecraftdouququ.module.combat.attribute;

import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import net.minecraft.entity.LivingEntity;

public final class DodgeRate {
    private DodgeRate() {
    }

    public static boolean roll(LivingEntity target, String effectText, double defaultPercent) {
        double dodgeChance = mob_skill_utils.extractPercent(effectText, defaultPercent) / 100.0D;
        return target.getRandom().nextDouble() < dodgeChance;
    }
}
