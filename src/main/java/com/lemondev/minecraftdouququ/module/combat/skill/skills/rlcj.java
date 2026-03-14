package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public final class rlcj implements mob_skill_handler {
    @Override
    public boolean onActive(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity caster,
            List<LivingEntity> allies,
            LivingEntity enemy,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        float base = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        Set<UUID> allyIds = new HashSet<>();
        for (LivingEntity ally : allies) {
            allyIds.add(ally.getUuid());
        }
        int hit = 0;
        for (LivingEntity target : caster.getEntityWorld().getEntitiesByClass(LivingEntity.class, caster.getBoundingBox().expand(5.0D), living -> living != caster && living.isAlive())) {
            if (allyIds.contains(target.getUuid())) {
                continue;
            }
            if (caster.squaredDistanceTo(target) > 25.0D) {
                continue;
            }
            if (target.getEntityWorld() instanceof ServerWorld world) {
                target.damage(world, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, base * 1.1F));
            }
            target.setOnFireFor(3);
            hit++;
        }
        return hit > 0;
    }
}
