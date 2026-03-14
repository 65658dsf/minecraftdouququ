package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public final class ysys implements mob_skill_handler {
    private static final int ACTIVE_COOLDOWN_TICKS = 15 * 20;
    private final Map<UUID, Long> nextInvisTick = new HashMap<>();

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
        long nextInvis = nextInvisTick.getOrDefault(target.getUuid(), 0L);
        if (currentTick < nextInvis) {
            return false;
        }
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 3 * 20, 0));
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 3 * 20, 1));
        nextInvisTick.put(target.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        if (target.getRandom().nextDouble() < 0.4D && target.getEntityWorld() instanceof ServerWorld) {
            return true;
        }
        return false;
    }
}
