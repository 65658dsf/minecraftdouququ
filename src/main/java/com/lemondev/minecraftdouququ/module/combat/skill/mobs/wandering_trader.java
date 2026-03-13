package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.TraderLlamaEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

public final class wandering_trader implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "隐身药水";
    private static final String PASSIVE_TWO_NAME = "绝版好货";
    private static final int ACTIVE_COOLDOWN_TICKS = 15 * 20;
    private static final int TOTEM_SECONDS = 5;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Long> nextInvisTick = new HashMap<>();
    private final Map<UUID, Long> totemUntil = new HashMap<>();
    private final Map<UUID, Boolean> summoned = new HashMap<>();
    private final java.util.List<LlamaInfo> llamas = new java.util.ArrayList<>();

    public wandering_trader(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        if (!summoned.getOrDefault(caster.getUuid(), false) && caster.getEntityWorld() instanceof ServerWorld world) {
            for (int i = 0; i < 2; i++) {
                TraderLlamaEntity llama = EntityType.TRADER_LLAMA.create(world, SpawnReason.EVENT);
                if (llama == null) {
                    continue;
                }
                llama.refreshPositionAndAngles(caster.getX() + (i == 0 ? 1.0D : -1.0D), caster.getY(), caster.getZ() + 0.8D, caster.getYaw(), 0.0F);
                world.spawnEntity(llama);
                long expireTick = currentTick + 40 * 20L;
                llamas.add(new LlamaInfo(llama.getUuid(), expireTick));
                summon_tracker.register(caster, llama, expireTick, "行商羊驼");
            }
            summoned.put(caster.getUuid(), true);
        }
        for (int i = llamas.size() - 1; i >= 0; i--) {
            LlamaInfo info = llamas.get(i);
            if (currentTick <= info.expireTick()) {
                continue;
            }
            if (caster.getEntityWorld() instanceof ServerWorld world) {
                var e = world.getEntity(info.uuid());
                if (e != null) {
                    e.discard();
                }
            }
            llamas.remove(i);
        }
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        return false;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        long totem = totemUntil.getOrDefault(target.getUuid(), 0L);
        if (totem > currentTick && target.getHealth() <= incomingDamage + 1.0E-4F) {
            target.setHealth(Math.max(1.0F, target.getMaxHealth() * 0.35F));
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 40, 1));
            if (target.getEntityWorld() instanceof ServerWorld world) {
                world.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, target.getX(), target.getBodyY(0.5D), target.getZ(), 30, 0.4D, 0.5D, 0.4D, 0.05D);
            }
            target.playSound(SoundEvents.ITEM_TOTEM_USE, 1.0F, 1.0F);
            totemUntil.remove(target.getUuid());
            return true;
        }
        long nextInvis = nextInvisTick.getOrDefault(target.getUuid(), 0L);
        if (currentTick >= nextInvis) {
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 3 * 20, 0));
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 3 * 20, 1));
            nextInvisTick.put(target.getUuid(), currentTick + ACTIVE_COOLDOWN_TICKS);
            mob_skill_utils.broadcast(server, target, ACTIVE_SKILL_NAME, Formatting.AQUA);
            if (target.getRandom().nextDouble() < 0.4D) {
                if (target.getEntityWorld() instanceof ServerWorld world) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        int count = 0;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            totemUntil.put(ally.getUuid(), currentTick + TOTEM_SECONDS * 20L);
            count++;
        }
        if (count == 0) {
            return false;
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }

    private record LlamaInfo(UUID uuid, long expireTick) {
    }
}
