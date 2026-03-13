package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

public final class frog implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "长舌捕食";
    private static final String PASSIVE_TWO_NAME = "吞噬岩浆";
    private static final int ACTIVE_COOLDOWN_TICKS = 8 * 20;
    private static final int STARUP_SECONDS = 6;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();

    public frog(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        caster.removeStatusEffect(StatusEffects.POISON);
        caster.removeStatusEffect(StatusEffects.WITHER);
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        LivingEntity farthest = null;
        double far = -1.0D;
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            double d = caster.squaredDistanceTo(enemy);
            if (d > far) {
                far = d;
                farthest = enemy;
            }
        }
        if (farthest == null) {
            return false;
        }
        Vec3d pull = new Vec3d(caster.getX() - farthest.getX(), 0.0D, caster.getZ() - farthest.getZ()).normalize().multiply(1.0D);
        farthest.setVelocity(farthest.getVelocity().add(pull.x, 0.1D, pull.z));
        var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        float damage = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        if (farthest.getEntityWorld() instanceof ServerWorld world) {
            farthest.damage(world, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, damage * 1.2F));
        }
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
            commonFunctions.applyHealPerSecond(ally, ally.getMaxHealth() * 0.08D, STARUP_SECONDS, currentTick);
            count++;
        }
        if (count == 0) {
            return false;
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
