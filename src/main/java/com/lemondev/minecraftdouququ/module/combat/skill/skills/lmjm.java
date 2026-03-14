package com.lemondev.minecraftdouququ.module.combat.skill.skills;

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

public final class lmjm implements mob_skill_handler {
    private static final int MAX_NINE_LIVES = 9;
    private final Map<UUID, Integer> lifeGuardUsed = new HashMap<>();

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
}
