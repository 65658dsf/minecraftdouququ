package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.summon_tracker;
import java.util.ArrayList;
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
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public final class fzfs implements mob_skill_handler {
    private final Map<UUID, List<CloneInfo>> clonesByCaster = new HashMap<>();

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
        List<CloneInfo> clones = clonesByCaster.get(caster.getUuid());
        if (clones == null || clones.isEmpty()) {
            return false;
        }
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
        if (clones.isEmpty()) {
            clonesByCaster.remove(caster.getUuid());
        }
        return false;
    }

    @Override
    public boolean onStarUp(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity caster,
            List<LivingEntity> allies,
            List<LivingEntity> enemies,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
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
        int seconds = mob_skill_utils.extractSeconds(effectText, 10);
        commonFunctions.applyHealPerSecond(clone, clone.getMaxHealth() * 0.04D, seconds, currentTick);
        world.spawnEntity(clone);
        long expireTick = currentTick + seconds * 20L;
        clonesByCaster.computeIfAbsent(caster.getUuid(), key -> new ArrayList<>()).add(new CloneInfo(clone.getUuid(), expireTick));
        summon_tracker.register(caster, clone, expireTick, "复制分身");
        return true;
    }

    private record CloneInfo(UUID uuid, long expireTick) {
    }
}
