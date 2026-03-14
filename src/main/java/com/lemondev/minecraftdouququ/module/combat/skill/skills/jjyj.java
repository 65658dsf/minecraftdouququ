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

public final class jjyj implements mob_skill_handler {
    private static final int ACTIVE_COOLDOWN_TICKS = 9 * 20;
    private static final int ACTIVE_BUFF_TICKS = 4 * 20;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Long> regenerationUntil = new HashMap<>();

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
        for (int i = allies.size() - 1; i >= 0; i--) {
            LivingEntity ally = allies.get(i);
            long until = regenerationUntil.getOrDefault(ally.getUuid(), 0L);
            if (until <= currentTick || !ally.isAlive()) {
                continue;
            }
            ally.heal(ally.getMaxHealth() * 0.03F / 20.0F);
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
        if (allies.isEmpty()) {
            return false;
        }
        LivingEntity ally = allies.get(Math.abs(caster.getRandom().nextInt()) % allies.size());
        if (!ally.isAlive()) {
            return false;
        }
        if ((caster.getRandom().nextInt() & 1) == 0) {
            regenerationUntil.put(ally.getUuid(), currentTick + ACTIVE_BUFF_TICKS);
        } else {
            ally.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, ACTIVE_BUFF_TICKS, 0));
        }
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        return true;
    }
}
