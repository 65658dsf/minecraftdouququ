package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Formatting;

public final class tadpole implements mob_skill_unit {
    private static final String PASSIVE_ACTIVE_NAME = "慌张游动";
    private static final String PASSIVE_STARUP_NAME = "变态发育";
    private static final double DODGE_CHANCE = 0.2D;
    private final Map<UUID, Boolean> upgraded = new ConcurrentHashMap<>();

    public tadpole(SkillCommonFunctions commonFunctions) {
    }

    @Override
    public boolean tryActive(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        return false;
    }

    @Override
    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, 1));
        return target.getRandom().nextDouble() < DODGE_CHANCE;
    }

    @Override
    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        if (upgraded.getOrDefault(caster.getUuid(), false)) {
            return false;
        }
        var hp = caster.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        var atk = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        var armor = caster.getAttributeInstance(EntityAttributes.ARMOR);
        if (hp != null) {
            hp.setBaseValue(hp.getBaseValue() * 2.0D);
        }
        if (atk != null) {
            atk.setBaseValue(atk.getBaseValue() * 2.0D);
        }
        if (armor != null) {
            armor.setBaseValue(armor.getBaseValue() * 2.0D);
        }
        upgraded.put(caster.getUuid(), true);
        mob_skill_utils.broadcast(server, caster, PASSIVE_STARUP_NAME, Formatting.LIGHT_PURPLE);
        return true;
    }
}
