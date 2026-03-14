package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.summon_tracker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public final class tgjw implements mob_skill_handler {
    private static final int GOLEM_DURATION_TICKS = 3 * 20;
    private final Map<UUID, Boolean> golemSummoned = new HashMap<>();
    private final List<GolemInfo> golems = new ArrayList<>();

    @Override
    public boolean onTick(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity caster,
            List<LivingEntity> allies,
            List<LivingEntity> enemies,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        for (int i = golems.size() - 1; i >= 0; i--) {
            GolemInfo info = golems.get(i);
            if (currentTick <= info.expireTick()) {
                continue;
            }
            if (caster.getEntityWorld() instanceof ServerWorld world) {
                var e = world.getEntity(info.uuid());
                if (e != null) {
                    e.discard();
                }
            }
            golems.remove(i);
        }
        return false;
    }

    @Override
    public boolean onBeforePhysicalDamage(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity target,
            LivingEntity attacker,
            float incomingDamage,
            List<LivingEntity> allies,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        if (target.getHealth() > target.getMaxHealth() * 0.3F || golemSummoned.getOrDefault(target.getUuid(), false)) {
            return false;
        }
        if (!(target.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }
        IronGolemEntity golem = EntityType.IRON_GOLEM.create(world, SpawnReason.EVENT);
        if (golem == null) {
            return false;
        }
        golem.refreshPositionAndAngles(target.getX() + 1.2D, target.getY(), target.getZ() + 0.8D, target.getYaw(), 0.0F);
        world.spawnEntity(golem);
        golemSummoned.put(target.getUuid(), true);
        long expireTick = currentTick + GOLEM_DURATION_TICKS;
        golems.add(new GolemInfo(golem.getUuid(), expireTick));
        summon_tracker.register(target, golem, expireTick, "铁哥救我");
        return false;
    }

    private record GolemInfo(UUID uuid, long expireTick) {
    }
}
