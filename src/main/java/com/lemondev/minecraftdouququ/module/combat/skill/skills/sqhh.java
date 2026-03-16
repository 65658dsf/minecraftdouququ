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
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

public final class sqhh implements mob_skill_handler {
    private static final int SUMMON_LIFETIME_TICKS = 10 * 20;
    private final List<SummonInfo> summoned = new ArrayList<>();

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
        for (int i = summoned.size() - 1; i >= 0; i--) {
            SummonInfo info = summoned.get(i);
            if (!(caster.getEntityWorld() instanceof ServerWorld) || currentTick > info.expireTick()) {
                if (worldEntity(caster, info.zombieUuid()) instanceof ZombieEntity zombie) {
                    zombie.discard();
                }
                summoned.remove(i);
            }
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
        for (int i = 0; i < 2; i++) {
            ZombieEntity zombie = EntityType.ZOMBIE.create(world, SpawnReason.EVENT);
            if (zombie == null) {
                continue;
            }
            Vec3d offset = new Vec3d((i == 0 ? 1 : -1) * 1.2D, 0.0D, 0.8D);
            zombie.refreshPositionAndAngles(caster.getX() + offset.x, caster.getY(), caster.getZ() + offset.z, caster.getYaw(), 0.0F);
            world.spawnEntity(zombie);
            long expireTick = currentTick + SUMMON_LIFETIME_TICKS;
            summoned.add(new SummonInfo(zombie.getUuid(), expireTick));
            summon_tracker.register(caster, zombie, expireTick, "尸群呼唤");
            applyInheritedAttributes(caster, zombie, 0.3D);
            created++;
        }
        return created > 0;
    }

    private void applyInheritedAttributes(LivingEntity caster, ZombieEntity zombie, double ratio) {
        copyPercent(caster, zombie, EntityAttributes.MAX_HEALTH, ratio, 1.0D);
        copyPercent(caster, zombie, EntityAttributes.ATTACK_DAMAGE, ratio, 1.0D);
        copyPercent(caster, zombie, EntityAttributes.MOVEMENT_SPEED, ratio, 0.2D);
        copyPercent(caster, zombie, EntityAttributes.ARMOR, ratio, 0.0D);
        copyPercent(caster, zombie, EntityAttributes.ARMOR_TOUGHNESS, ratio, 0.0D);
        copyPercent(caster, zombie, EntityAttributes.KNOCKBACK_RESISTANCE, ratio, 0.0D);
        var hp = zombie.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        zombie.setHealth((float) (hp != null ? hp.getBaseValue() : 6.0D));
    }

    private void copyPercent(
            LivingEntity caster,
            ZombieEntity zombie,
            net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.attribute.EntityAttribute> attribute,
            double ratio,
            double minValue
    ) {
        var source = caster.getAttributeInstance(attribute);
        var target = zombie.getAttributeInstance(attribute);
        if (target == null) {
            return;
        }
        double sourceValue = source != null ? source.getValue() : minValue;
        target.setBaseValue(Math.max(minValue, sourceValue * ratio));
    }

    private net.minecraft.entity.Entity worldEntity(LivingEntity caster, UUID uuid) {
        if (!(caster.getEntityWorld() instanceof ServerWorld world)) {
            return null;
        }
        return world.getEntity(uuid);
    }

    private record SummonInfo(UUID zombieUuid, long expireTick) {
    }
}
