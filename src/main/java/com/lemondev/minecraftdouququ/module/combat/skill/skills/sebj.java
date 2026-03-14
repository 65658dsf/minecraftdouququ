package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;

public final class sebj implements mob_skill_handler {
    private static final int PASSIVE_WAIT_TICKS = 3 * 20;
    private final Map<UUID, Long> lastDamageTick = new HashMap<>();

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
        long last = lastDamageTick.getOrDefault(caster.getUuid(), Long.MIN_VALUE);
        if (currentTick - last >= PASSIVE_WAIT_TICKS) {
            caster.heal(caster.getMaxHealth() * 0.02F / 20.0F);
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
        lastDamageTick.put(target.getUuid(), currentTick);
        return false;
    }
}
