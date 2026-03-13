package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

public final class sniffer implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "掘地寻宝";
    private static final String PASSIVE_TWO_NAME = "远古复苏";
    private static final int ACTIVE_COOLDOWN_TICKS = 12 * 20;
    private static final int STARUP_SECONDS = 10;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Boolean> baseApplied = new HashMap<>();

    public sniffer(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        if (baseApplied.getOrDefault(caster.getUuid(), false)) {
            return;
        }
        var hp = caster.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (hp != null) {
            hp.setBaseValue(hp.getBaseValue() * 1.2D);
        }
        baseApplied.put(caster.getUuid(), true);
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        int affected = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive() || caster.squaredDistanceTo(ally) > 64.0D) {
                continue;
            }
            ally.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 5 * 20, 0));
            affected++;
        }
        if (affected == 0) {
            return false;
        }
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        target.setVelocity(0.0D, target.getVelocity().y, 0.0D);
        return false;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        int count = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            ally.heal(ally.getMaxHealth() * 0.25F);
            commonFunctions.applyTemporaryMaxHealthPercent(ally, 0.2D, STARUP_SECONDS, currentTick);
            count++;
        }
        if (count == 0) {
            return false;
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
