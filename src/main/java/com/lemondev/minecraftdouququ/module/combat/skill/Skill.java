package com.lemondev.minecraftdouququ.module.combat.skill;

import net.minecraft.util.Identifier;

public interface Skill {
    Identifier id();

    int cooldownTicks();

    boolean canCast(SkillContext context);

    void cast(SkillContext context);
}
