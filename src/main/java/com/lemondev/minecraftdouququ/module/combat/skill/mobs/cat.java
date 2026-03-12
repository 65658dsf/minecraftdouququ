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
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;

public final class cat implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "威慑嘶吼";
    private static final String PASSIVE_TWO_NAME = "早安礼物";
    private static final int ACTIVE_COOLDOWN_TICKS = 12 * 20;
    private static final int FEAR_TICKS = 30;
    private static final int STARUP_BUFF_SECONDS = 8;
    private static final int MAX_NINE_LIVES = 9;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Integer> lifeGuardUsed = new HashMap<>();

    public cat(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        int affected = 0;
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            if (enemy.squaredDistanceTo(caster) > 64.0D) {
                continue;
            }
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, FEAR_TICKS, 10));
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, FEAR_TICKS, 2));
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
        if (target.getHealth() > incomingDamage + 1.0E-4F) {
            return false;
        }
        int used = lifeGuardUsed.getOrDefault(target.getUuid(), 0);
        if (used >= MAX_NINE_LIVES) {
            return false;
        }
        lifeGuardUsed.put(target.getUuid(), used + 1);
        target.setHealth(Math.max(1.0F, target.getMaxHealth() * 0.3F));
        var attackAttr = target.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        if (attackAttr != null) {
            attackAttr.setBaseValue(attackAttr.getBaseValue() * 0.9D);
        }
        var maxHealthAttr = target.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (maxHealthAttr != null) {
            maxHealthAttr.setBaseValue(Math.max(1.0D, maxHealthAttr.getBaseValue() * 0.9D));
            if (target.getHealth() > target.getMaxHealth()) {
                target.setHealth(target.getMaxHealth());
            }
        }
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 20, 4));
        if (target.getEntityWorld() instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, target.getX(), target.getBodyY(0.5D), target.getZ(), 30, 0.4D, 0.5D, 0.4D, 0.05D);
        }
        target.playSound(SoundEvents.ITEM_TOTEM_USE, 1.0F, 1.0F);
        return true;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        LivingEntity highestHealthAlly = null;
        float highestHealth = Float.NEGATIVE_INFINITY;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            if (ally.getMaxHealth() > highestHealth) {
                highestHealth = ally.getMaxHealth();
                highestHealthAlly = ally;
            }
        }
        if (highestHealthAlly == null) {
            return false;
        }
        if ((caster.getRandom().nextInt() & 1) == 0) {
            commonFunctions.applyAttackBuffPercent(highestHealthAlly, 0.3D, STARUP_BUFF_SECONDS, currentTick);
        } else {
            highestHealthAlly.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, STARUP_BUFF_SECONDS * 20, 1));
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
