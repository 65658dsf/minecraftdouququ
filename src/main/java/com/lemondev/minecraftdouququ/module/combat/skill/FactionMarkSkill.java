package com.lemondev.minecraftdouququ.module.combat.skill;

import com.lemondev.minecraftdouququ.MinecraftDouququMod;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

public final class FactionMarkSkill implements Skill {
    private static final Identifier ID = Identifier.of(MinecraftDouququMod.MOD_ID, "faction_mark");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public int cooldownTicks() {
        return 20 * 5;
    }

    @Override
    public boolean canCast(SkillContext context) {
        return context.data().markedArea() != null;
    }

    @Override
    public void cast(SkillContext context) {
        context.player().sendMessage(Text.literal("阵营范围标记生效").formatted(Formatting.GOLD), true);
    }
}
