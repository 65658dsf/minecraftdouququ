package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public final class sgys implements mob_skill_handler {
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
        if (!(target.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }
        float ratio = 0.85F;
        if (skfy.isShellActive(target, currentTick)) {
            ratio = 0.2F;
        }
        float reduced = Math.max(0.0F, incomingDamage * ratio);
        if (reduced > 0.0F) {
            target.damage(world, attacker.getDamageSources().mobAttack(attacker), mob_skill_utils.withStarCoefficient(attacker, reduced));
        }
        return true;
    }
}
