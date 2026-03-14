package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

public final class jzps implements mob_skill_handler {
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
        LivingEntity lowestEnemy = null;
        float lowestHealth = Float.POSITIVE_INFINITY;
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            if (enemy.getHealth() < lowestHealth) {
                lowestHealth = enemy.getHealth();
                lowestEnemy = enemy;
            }
        }
        if (lowestEnemy == null) {
            return false;
        }
        Vec3d dash = new Vec3d(lowestEnemy.getX() - caster.getX(), 0.0D, lowestEnemy.getZ() - caster.getZ()).normalize().multiply(1.0D);
        caster.setVelocity(caster.getVelocity().add(dash.x, 0.25D, dash.z));
        var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        float baseDamage = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        if (lowestEnemy.getEntityWorld() instanceof ServerWorld world) {
            lowestEnemy.damage(world, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, baseDamage * 3.0F));
        }
        lowestEnemy.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 2 * 20, 10));
        return true;
    }
}
