package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

@SuppressWarnings("unused")
public final class turtle implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "缩壳防御";
    private static final String PASSIVE_TWO_NAME = "长者赐福";
    private static final int ACTIVE_COOLDOWN_TICKS = 12 * 20;
    private static final int SHELL_TICKS = 3 * 20;
    private static final int BLESS_TICKS = 5 * 20;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Long> shellActiveUntil = new HashMap<>();

    public turtle(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        Long until = shellActiveUntil.get(caster.getUuid());
        if (until != null && currentTick <= until) {
            caster.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 25, 10));
            caster.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 25, 2));
        }
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        shellActiveUntil.put(caster.getUuid(), currentTick + SHELL_TICKS);
        nextCastTick.put(caster.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
        mob_skill_utils.broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        if (!(target.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }
        float ratio = 0.85F;
        Long until = shellActiveUntil.get(target.getUuid());
        if (until != null && currentTick <= until) {
            ratio = 0.2F;
        }
        float reduced = Math.max(0.0F, incomingDamage * ratio);
        if (reduced > 0.0F) {
            target.damage(world, attacker.getDamageSources().mobAttack(attacker), mob_skill_utils.withStarCoefficient(attacker, reduced));
        }
        return true;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        LivingEntity lowest = mob_skill_utils.findLowestHealth(allies);
        if (lowest == null) {
            return false;
        }
        lowest.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, BLESS_TICKS, 2));
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
