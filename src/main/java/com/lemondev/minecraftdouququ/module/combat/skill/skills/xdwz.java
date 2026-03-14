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

public final class xdwz implements mob_skill_handler {
    private static final int CAMOUFLAGE_TICKS = 2 * 20;
    private final Map<UUID, Long> lastDamagedTick = new HashMap<>();
    private final Map<UUID, Boolean> camouflageReady = new HashMap<>();

    @Override
    public boolean onTick(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity caster,
            List<LivingEntity> allies,
            List<LivingEntity> enemies,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        long last = lastDamagedTick.getOrDefault(caster.getUuid(), Long.MIN_VALUE);
        if (currentTick - last >= CAMOUFLAGE_TICKS && !camouflageReady.getOrDefault(caster.getUuid(), false)) {
            caster.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, CAMOUFLAGE_TICKS, 0));
            commonFunctions.applyAttackBuffPercent(caster, 1.0D, 2, currentTick);
            camouflageReady.put(caster.getUuid(), true);
        }
        return false;
    }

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
        lastDamagedTick.put(target.getUuid(), currentTick);
        camouflageReady.put(target.getUuid(), false);
        return false;
    }
}
