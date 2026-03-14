package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public final class lj implements mob_skill_handler {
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
        double reduction = mob_skill_utils.extractPercent(effectText, 20.0D) / 100.0D;
        float reduced = Math.max(0.0F, incomingDamage * (float) (1.0D - reduction));
        if (reduced > 0.0F) {
            target.damage(world, attacker.getDamageSources().mobAttack(attacker), mob_skill_utils.withStarCoefficient(attacker, reduced));
        }
        return true;
    }
}
