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

public final class skfy implements mob_skill_handler {
    private static final int ACTIVE_COOLDOWN_TICKS = 12 * 20;
    private static final int SHELL_TICKS = 3 * 20;
    private static final Map<UUID, Long> SHELL_ACTIVE_UNTIL = new HashMap<>();
    private final Map<UUID, Long> nextCastTick = new HashMap<>();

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
        Long until = SHELL_ACTIVE_UNTIL.get(caster.getUuid());
        if (until != null && currentTick <= until) {
            caster.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 25, 10));
            caster.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 25, 2));
        }
        return false;
    }

    @Override
    public boolean onActive(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity caster,
            List<LivingEntity> allies,
            LivingEntity enemy,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        SHELL_ACTIVE_UNTIL.put(caster.getUuid(), currentTick + SHELL_TICKS);
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        return true;
    }

    public static boolean isShellActive(LivingEntity target, long currentTick) {
        Long until = SHELL_ACTIVE_UNTIL.get(target.getUuid());
        return until != null && currentTick <= until;
    }
}
