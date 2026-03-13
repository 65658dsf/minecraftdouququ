package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.runtime.CombatRuntime;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public final class summon_tracker {
    private static final Map<UUID, SummonMeta> SUMMONS = new ConcurrentHashMap<>();

    private summon_tracker() {
    }

    public static void register(LivingEntity owner, LivingEntity entity, long expireTick, String sourceSkillName) {
        SUMMONS.put(entity.getUuid(), new SummonMeta(expireTick, sourceSkillName));
        MinecraftServer server = entity.getEntityWorld().getServer();
        if (server != null) {
            CombatRuntime.get().bindSummonFaction(server, owner, entity);
        }
        applyDisplay(entity, expireTick, entity.getEntityWorld().getTime(), sourceSkillName);
    }

    public static boolean isTracked(UUID uuid) {
        return SUMMONS.containsKey(uuid);
    }

    public static void tick(MinecraftServer server, long currentTick) {
        Iterator<Map.Entry<UUID, SummonMeta>> iterator = SUMMONS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, SummonMeta> entry = iterator.next();
            Entity entity = findEntity(server, entry.getKey());
            if (entity == null) {
                CombatRuntime.get().unbindSummonFaction(entry.getKey());
                iterator.remove();
                continue;
            }
            long remainTicks = entry.getValue().expireTick() - currentTick;
            if (remainTicks <= 0L) {
                entity.discard();
                CombatRuntime.get().unbindSummonFaction(entry.getKey());
                iterator.remove();
                continue;
            }
            applyDisplay(entity, entry.getValue().expireTick(), currentTick, entry.getValue().sourceSkillName());
        }
    }

    private static void applyDisplay(Entity entity, long expireTick, long currentTick, String sourceSkillName) {
        long remainTicks = Math.max(0L, expireTick - currentTick);
        long seconds = (remainTicks + 19L) / 20L;
        String name = entity.getType().getName().getString()
                + " [召唤物] "
                + sourceSkillName
                + " "
                + seconds
                + "s";
        entity.setCustomName(Text.literal(name).formatted(Formatting.LIGHT_PURPLE));
        entity.setCustomNameVisible(true);
    }

    private static Entity findEntity(MinecraftServer server, UUID uuid) {
        for (ServerWorld world : server.getWorlds()) {
            Entity entity = world.getEntity(uuid);
            if (entity != null) {
                return entity;
            }
        }
        return null;
    }

    private record SummonMeta(long expireTick, String sourceSkillName) {
    }
}
