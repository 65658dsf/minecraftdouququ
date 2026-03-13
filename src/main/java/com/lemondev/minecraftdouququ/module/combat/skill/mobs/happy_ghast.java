package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

public final class happy_ghast implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "治愈火球";
    private static final String PASSIVE_TWO_NAME = "欢声笑语";
    private static final int ACTIVE_COOLDOWN_TICKS = 8 * 20;
    private static final int STARUP_SECONDS = 6;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();

    public happy_ghast(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        caster.removeStatusEffect(StatusEffects.SLOWNESS);
        caster.removeStatusEffect(StatusEffects.WEAKNESS);
        caster.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 10, 0));
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        LivingEntity lowest = mob_skill_utils.findLowestHealth(allies);
        if (lowest == null) {
            return false;
        }
        lowest.heal(lowest.getMaxHealth() * 0.35F);
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        return false;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        int count = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            commonFunctions.applyAttackBuffPercent(ally, 0.15D, STARUP_SECONDS, currentTick);
            ally.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, STARUP_SECONDS * 20, 0));
            count++;
        }
        if (count == 0) {
            return false;
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
