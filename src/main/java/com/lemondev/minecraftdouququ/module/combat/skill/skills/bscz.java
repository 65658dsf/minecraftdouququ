package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;

public final class bscz implements mob_skill_handler {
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
        caster.setHealth(caster.getMaxHealth());
        double boostPercent = com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils.extractPercent(effectText, 20.0D) / 100.0D;
        RegistryEntry<net.minecraft.entity.attribute.EntityAttribute> maxHealthAttr = EntityAttributes.MAX_HEALTH;
        var maxHealth = caster.getAttributeInstance(maxHealthAttr);
        if (maxHealth != null) {
            maxHealth.setBaseValue(maxHealth.getBaseValue() * (1.0D + boostPercent));
            return true;
        }
        commonFunctions.applyTemporaryMaxHealthPercent(caster, boostPercent, 99999, currentTick);
        return true;
    }
}
