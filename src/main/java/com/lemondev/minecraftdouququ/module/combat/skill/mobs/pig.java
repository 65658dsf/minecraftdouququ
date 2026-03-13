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
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public final class pig {
    private static final String ACTIVE_SKILL_NAME = "冲撞拱泥";
    private static final String PASSIVE_REDUCTION_NAME = "厚皮脂肪";
    private static final String PASSIVE_STARUP_NAME = "饱食成长";
    private final SkillCommonFunctions commonFunctions;
    private final Map<UUID, Long> nextCastTick = new HashMap<>();
    private final Map<UUID, Integer> starUpStacks = new HashMap<>();

    public pig(SkillCommonFunctions commonFunctions) {
        this.commonFunctions = commonFunctions;
    }

    public boolean tryActive(MinecraftServer server, LivingEntity caster, LivingEntity enemy, long currentTick) {
        if (enemy == null) {
            return false;
        }
        long next = nextCastTick.getOrDefault(caster.getUuid(), 0L);
        if (currentTick < next) {
            return false;
        }
        if (!(enemy.getEntityWorld() instanceof ServerWorld enemyWorld)) {
            return false;
        }
        var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        float base = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        enemy.damage(enemyWorld, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, base * 1.5F));
        enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 3 * 20, 0));
        nextCastTick.put(caster.getUuid(), currentTick + 10L * 20L);
        broadcast(server, caster, ACTIVE_SKILL_NAME, Formatting.AQUA);
        return true;
    }

    public boolean handleIncomingDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage) {
        if (!(target.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }
        float reduced = Math.max(0.0F, incomingDamage * 0.85F);
        if (reduced > 0.0F) {
            target.damage(world, attacker.getDamageSources().mobAttack(attacker), mob_skill_utils.withStarCoefficient(attacker, reduced));
        }
        return true;
    }

    public boolean onStarUp(MinecraftServer server, LivingEntity caster, long currentTick) {
        caster.setHealth(caster.getMaxHealth());
        int stacks = starUpStacks.getOrDefault(caster.getUuid(), 0);
        starUpStacks.put(caster.getUuid(), stacks + 1);
        RegistryEntry<net.minecraft.entity.attribute.EntityAttribute> maxHealthAttr = EntityAttributes.MAX_HEALTH;
        var maxHealth = caster.getAttributeInstance(maxHealthAttr);
        if (maxHealth != null) {
            double boosted = maxHealth.getBaseValue() * 1.2D;
            maxHealth.setBaseValue(boosted);
        } else {
            commonFunctions.applyTemporaryMaxHealthPercent(caster, 0.2D, 99999, currentTick);
        }
        broadcast(server, caster, PASSIVE_STARUP_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }

    private void broadcast(MinecraftServer server, LivingEntity caster, String skillName, Formatting color) {
        String casterName = caster.getType().getName().getString();
        server.getPlayerManager().broadcast(Text.literal(casterName + " 释放了技能【" + skillName + "】").formatted(color), false);
    }
}
