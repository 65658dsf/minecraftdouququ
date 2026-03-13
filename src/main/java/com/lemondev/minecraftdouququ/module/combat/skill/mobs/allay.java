package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

@SuppressWarnings("unused")
public final class allay implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "物品递送";
    private static final String PASSIVE_TWO_NAME = "复制分身";
    private static final int ACTIVE_COOLDOWN_TICKS = 6 * 20;
    private static final int CLONE_DURATION_TICKS = 10 * 20;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final java.util.List<CloneInfo> clones = new java.util.ArrayList<>();

    public allay(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        for (int i = clones.size() - 1; i >= 0; i--) {
            CloneInfo info = clones.get(i);
            if (currentTick <= info.expireTick()) {
                continue;
            }
            if (caster.getEntityWorld() instanceof ServerWorld world) {
                var entity = world.getEntity(info.uuid());
                if (entity != null) {
                    entity.discard();
                }
            }
            clones.remove(i);
        }
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        LivingEntity target = allies.isEmpty() ? null : allies.get(Math.abs(caster.getRandom().nextInt()) % allies.size());
        if (target == null || !target.isAlive()) {
            return false;
        }
        target.heal(target.getMaxHealth() * 0.15F);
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
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }
        var clone = EntityType.ALLAY.create(world, SpawnReason.EVENT);
        if (clone == null) {
            return false;
        }
        clone.refreshPositionAndAngles(caster.getX() + 0.8D, caster.getY(), caster.getZ(), caster.getYaw(), 0.0F);
        var hp = clone.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        var atk = clone.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        var casterHp = caster.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        var casterAtk = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        if (hp != null) {
            hp.setBaseValue((casterHp != null ? casterHp.getValue() : 10.0D) * 0.5D);
        }
        if (atk != null) {
            atk.setBaseValue((casterAtk != null ? casterAtk.getValue() : 1.0D) * 0.5D);
        }
        clone.setHealth((float) (hp != null ? hp.getBaseValue() : 5.0D));
        clone.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, CLONE_DURATION_TICKS, 0));
        world.spawnEntity(clone);
        long expireTick = currentTick + CLONE_DURATION_TICKS;
        clones.add(new CloneInfo(clone.getUuid(), expireTick));
        summon_tracker.register(caster, clone, expireTick, PASSIVE_TWO_NAME);
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }

    @Override
    public void onAllySkillCast(MinecraftServer server, LivingEntity allyCaster, LivingEntity allyTarget, List<LivingEntity> allies, long currentTick) {
        if (allies.contains(allyCaster)) {
            allyCaster.heal(allyCaster.getMaxHealth() * 0.05F);
            allyCaster.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 20, 0));
        }
    }

    private record CloneInfo(UUID uuid, long expireTick) {
    }
}
