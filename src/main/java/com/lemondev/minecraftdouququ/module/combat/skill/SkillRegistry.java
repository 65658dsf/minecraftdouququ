package com.lemondev.minecraftdouququ.module.combat.skill;

import com.lemondev.minecraftdouququ.module.combat.faction.Faction;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.MobSkillExecutor;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.chicken;

import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;

public final class SkillRegistry {
    private static final SkillRegistry INSTANCE = new SkillRegistry();
    private static final Identifier CHICKEN_ID = Identifier.of("minecraft", "chicken");
    private final chicken chickenSkill = new chicken();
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
        Identifier entityId = Registries.ENTITY_TYPE.getId(entity.getType());
        if (CHICKEN_ID.equals(entityId)) {
            chickenSkill.tryCast(server, entity, allies, server.getTicks());
        }
        LivingEntity primaryEnemy = findNearestEnemy(entity, enemies);
        boolean casted = mobSkillExecutor.tickActiveSkills(server, entity, allies, primaryEnemy, server.getTicks());
        if (casted) {
            mobSkillExecutor.onAllySkillCast(server, entity, primaryEnemy, allies, server.getTicks());
        }
    }

    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies) {
        Identifier entityId = Registries.ENTITY_TYPE.getId(target.getType());
        if (CHICKEN_ID.equals(entityId)) {
            return chickenSkill.tryDodge(server, target, attacker);
        }
        return mobSkillExecutor.beforePhysicalDamage(server, target, attacker, incomingDamage, allies, server.getTicks());
    }

    public void onStarUp(MinecraftServer server, LivingEntity entity, Faction faction, List<LivingEntity> allies, List<LivingEntity> enemies) {
        Identifier entityId = Registries.ENTITY_TYPE.getId(entity.getType());
        if (CHICKEN_ID.equals(entityId)) {
            chickenSkill.onStarUp(server, entity, allies);
        }
        mobSkillExecutor.onStarUp(server, entity, allies, enemies, server.getTicks());
    }

    private LivingEntity findNearestEnemy(LivingEntity source, List<LivingEntity> enemies) {
        LivingEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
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
