package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public final class hpzf implements mob_skill_handler {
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
        if (!(target.getEntityWorld() instanceof ServerWorld world) || attacker == null) {
            return false;
        }
        double reducedPercent = 1.0D - (extractPercent(effectText, 15.0D) / 100.0D);
        float reduced = (float) Math.max(0.0D, incomingDamage * Math.max(0.0D, reducedPercent));
        if (reduced <= 0.0F) {
            return true;
        }
        target.damage(world, attacker.getDamageSources().mobAttack(attacker), reduced);
        return true;
    }

    private double extractPercent(String text, double fallback) {
        if (text == null) {
            return fallback;
        }
        return com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils.extractPercent(text, fallback);
    }
}
