package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

public final class smtj implements mob_skill_handler {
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
        if (enemy == null || !enemy.isAlive()) {
            return false;
        }
        Vec3d dash = new Vec3d(enemy.getX() - caster.getX(), 0.0D, enemy.getZ() - caster.getZ()).normalize().multiply(1.1D);
        caster.setVelocity(caster.getVelocity().add(dash.x, 0.2D, dash.z));
        var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        float damage = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
        if (enemy.getEntityWorld() instanceof ServerWorld world) {
            enemy.damage(world, caster.getDamageSources().mobAttack(caster), mob_skill_utils.withStarCoefficient(caster, damage * 1.4F));
        }
        enemy.setVelocity(enemy.getVelocity().add(dash.x * 0.7D, 0.2D, dash.z * 0.7D));
        return true;
    }
}
