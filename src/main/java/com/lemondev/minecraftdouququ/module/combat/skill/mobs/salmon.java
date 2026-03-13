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
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

public final class salmon implements mob_skill_unit {
    private static final String ACTIVE_SKILL_NAME = "逆流而上";
    private static final String PASSIVE_TWO_NAME = "产卵洄游";
    private static final int ACTIVE_COOLDOWN_TICKS = 6 * 20;
    private static final int STARUP_SECONDS = 5;
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();

    public salmon(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    @Override
    public void tickPassive(LivingEntity caster, long currentTick) {
        int aquaticAllies = 0;
        if (caster.getEntityWorld() instanceof ServerWorld world) {
            for (var entity : world.iterateEntities()) {
                if (entity == caster || !(entity instanceof LivingEntity ally) || !ally.isAlive()) {
                    continue;
                }
                String id = ally.getType().toString();
                if (id.contains("fish") || id.contains("salmon") || id.contains("cod") || id.contains("squid") || id.contains("axolotl") || id.contains("tadpole")) {
                    aquaticAllies++;
                }
            }
        }
        int amp = Math.min(4, aquaticAllies);
        caster.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 25, amp));
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        if (enemies.isEmpty()) {
            return false;
        }
        var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        float base = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        int hit = 0;
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            if (caster.squaredDistanceTo(enemy) > 100.0D) {
                continue;
            }
            if (enemy.getEntityWorld() instanceof ServerWorld world) {
                enemy.damage(world, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, base * 1.3F));
                hit++;
            }
        }
        if (hit == 0) {
            return false;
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
        if (caster.getHealth() <= 1.0F) {
            return false;
        }
        caster.setHealth(Math.max(1.0F, caster.getHealth() * 0.8F));
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            commonFunctions.applyAttackBuffPercent(ally, 0.3D, STARUP_SECONDS, currentTick);
        }
        mob_skill_utils.broadcast(server, caster, PASSIVE_TWO_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
