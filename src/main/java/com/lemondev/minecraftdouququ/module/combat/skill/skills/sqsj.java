package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.mobs.summon_tracker;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

public final class sqsj implements mob_skill_handler {
    private static final int SUMMON_DURATION_TICKS = 5 * 20;
    private final List<SummonInfo> summons = new ArrayList<>();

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
        for (int i = summons.size() - 1; i >= 0; i--) {
            SummonInfo info = summons.get(i);
            if (currentTick <= info.expireTick()) {
                continue;
            }
            if (caster.getEntityWorld() instanceof ServerWorld world) {
                var entity = world.getEntity(info.uuid());
                if (entity != null) {
                    entity.discard();
                }
            }
            summons.remove(i);
        }
        return false;
    }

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
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }
        int created = 0;
        for (int i = 0; i < 3; i++) {
            SkeletonEntity skeleton = EntityType.SKELETON.create(world, SpawnReason.EVENT);
            if (skeleton == null) {
                continue;
            }
            Vec3d offset = new Vec3d((i - 1) * 1.2D, 0.0D, 1.0D);
            skeleton.refreshPositionAndAngles(caster.getX() + offset.x, caster.getY(), caster.getZ() + offset.z, caster.getYaw(), 0.0F);
            var atk = skeleton.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            var casterAtk = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            if (atk != null) {
                atk.setBaseValue((casterAtk != null ? casterAtk.getValue() : 1.0D) * 0.2D);
            }
            world.spawnEntity(skeleton);
            long expireTick = currentTick + SUMMON_DURATION_TICKS;
            summons.add(new SummonInfo(skeleton.getUuid(), expireTick));
            summon_tracker.register(caster, skeleton, expireTick, "四骑士降临");
            created++;
        }
        return created > 0;
    }

    private record SummonInfo(UUID uuid, long expireTick) {
    }
}
