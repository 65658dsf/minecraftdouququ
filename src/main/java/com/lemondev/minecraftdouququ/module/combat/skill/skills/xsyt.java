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
import net.minecraft.entity.passive.TraderLlamaEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public final class xsyt implements mob_skill_handler {
    private final Map<UUID, Boolean> summoned = new HashMap<>();
    private final List<LlamaInfo> llamas = new ArrayList<>();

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
        if (!summoned.getOrDefault(caster.getUuid(), false) && caster.getEntityWorld() instanceof ServerWorld world) {
            for (int i = 0; i < 2; i++) {
                TraderLlamaEntity llama = EntityType.TRADER_LLAMA.create(world, SpawnReason.EVENT);
                if (llama == null) {
                    continue;
                }
                llama.refreshPositionAndAngles(caster.getX() + (i == 0 ? 1.0D : -1.0D), caster.getY(), caster.getZ() + 0.8D, caster.getYaw(), 0.0F);
                world.spawnEntity(llama);
                long expireTick = currentTick + 40 * 20L;
                llamas.add(new LlamaInfo(llama.getUuid(), expireTick));
                summon_tracker.register(caster, llama, expireTick, "行商羊驼");
            }
            summoned.put(caster.getUuid(), true);
        }
        for (int i = llamas.size() - 1; i >= 0; i--) {
            LlamaInfo info = llamas.get(i);
            if (currentTick <= info.expireTick()) {
                continue;
            }
            if (caster.getEntityWorld() instanceof ServerWorld world) {
                var e = world.getEntity(info.uuid());
                if (e != null) {
                    e.discard();
                }
            }
            llamas.remove(i);
        }
        return false;
    }

    private record LlamaInfo(UUID uuid, long expireTick) {
    }
}
