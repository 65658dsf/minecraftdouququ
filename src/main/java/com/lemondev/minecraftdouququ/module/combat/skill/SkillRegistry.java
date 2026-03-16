package com.lemondev.minecraftdouququ.module.combat.skill;

import com.lemondev.minecraftdouququ.module.combat.faction.Faction;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.MobSkillExecutor;
import com.lemondev.minecraftdouququ.module.combat.skill.skills.xdwz;

import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;

public final class SkillRegistry {
    private static final SkillRegistry INSTANCE = new SkillRegistry();
    private final MobSkillExecutor mobSkillExecutor = new MobSkillExecutor();

    private SkillRegistry() {
    }

    public static SkillRegistry get() {
        return INSTANCE;
    }

    public void initialize() {
        mobSkillExecutor.initialize();
    }

    public void tickGlobal(MinecraftServer server) {
        mobSkillExecutor.tickGlobal(server, server.getTicks());
    }

    public void tickAutoSkills(MinecraftServer server, LivingEntity entity, Faction faction, List<LivingEntity> allies, List<LivingEntity> enemies) {
        if (!entity.isAlive()) {
            return;
        }
        LivingEntity primaryEnemy = findNearestEnemy(entity, enemies);
        boolean casted = mobSkillExecutor.tickActiveSkills(server, entity, allies, primaryEnemy, server.getTicks());
        if (casted) {
            mobSkillExecutor.onAllySkillCast(server, entity, primaryEnemy, allies, server.getTicks());
        }
    }

    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies) {
        return mobSkillExecutor.beforePhysicalDamage(server, target, attacker, incomingDamage, allies, server.getTicks());
    }

    public void onStarUp(MinecraftServer server, LivingEntity entity, Faction faction, List<LivingEntity> allies, List<LivingEntity> enemies) {
        mobSkillExecutor.onStarUp(server, entity, allies, enemies, server.getTicks());
    }

    public boolean castSkillById(MinecraftServer server, LivingEntity caster, LivingEntity target, String skillId) {
        return mobSkillExecutor.castSkillById(server, caster, target, skillId, server.getTicks());
    }

    public List<String> allSkillIds() {
        return mobSkillExecutor.getAvailableSkillIds();
    }

    public double critChanceBuffPercent(LivingEntity entity, long currentTick) {
        return mobSkillExecutor.getCritChanceBuffPercent(entity, currentTick);
    }

    public double critDamageBuffPercent(LivingEntity entity, long currentTick) {
        return mobSkillExecutor.getCritDamageBuffPercent(entity, currentTick);
    }

    public double attackSpeedBuffPercent(LivingEntity entity, long currentTick) {
        return mobSkillExecutor.getAttackSpeedBuffPercent(entity, currentTick);
    }

    private LivingEntity findNearestEnemy(LivingEntity source, List<LivingEntity> enemies) {
        LivingEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            if (xdwz.isUntargetableForStealth(enemy, source.getEntityWorld().getServer().getTicks())) {
                continue;
            }
            double distance = source.squaredDistanceTo(enemy);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = enemy;
            }
        }
        return nearest;
    }
}
