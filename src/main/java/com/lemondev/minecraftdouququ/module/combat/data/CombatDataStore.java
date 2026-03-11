package com.lemondev.minecraftdouququ.module.combat.data;

import com.mojang.serialization.Codec;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.WorldSavePath;

public final class CombatDataStore {
    private static final Codec<UUID> UUID_CODEC = Codec.STRING.xmap(UUID::fromString, UUID::toString);
    private final Map<UUID, PlayerCombatData> playerData = new HashMap<>();
    private final Map<UUID, String> entityFactions = new HashMap<>();
    private boolean dirty;
    private Path savePath;

    public void init(MinecraftServer server) {
        savePath = server.getSavePath(WorldSavePath.ROOT).resolve("minecraftdouququ_combat_data.nbt");
        load();
    }

    public PlayerCombatData getOrCreate(UUID playerUuid) {
        return playerData.computeIfAbsent(playerUuid, uuid -> new PlayerCombatData());
    }

    public Map<UUID, PlayerCombatData> all() {
        return playerData;
    }

    public void put(UUID playerUuid, PlayerCombatData data) {
        playerData.put(playerUuid, data);
        dirty = true;
    }

    public void setEntityFaction(UUID entityUuid, String factionId) {
        entityFactions.put(entityUuid, factionId);
        dirty = true;
    }

    public Optional<String> getEntityFaction(UUID entityUuid) {
        return Optional.ofNullable(entityFactions.get(entityUuid));
    }

    public Map<UUID, String> allEntityFactions() {
        return Map.copyOf(entityFactions);
    }

    public void removeEntityFaction(UUID entityUuid) {
        if (entityFactions.remove(entityUuid) != null) {
            dirty = true;
        }
    }

    public void clearEntityFactions() {
        entityFactions.clear();
        dirty = true;
    }

    public void markDirty() {
        dirty = true;
    }

    public void saveIfDirty() {
        if (!dirty) {
            return;
        }
        save();
        dirty = false;
    }

    public void reset(UUID playerUuid) {
        playerData.put(playerUuid, new PlayerCombatData());
        dirty = true;
    }

    public void resetAll() {
        playerData.clear();
        entityFactions.clear();
        dirty = true;
    }

    private void load() {
        playerData.clear();
        entityFactions.clear();
        if (savePath == null || !Files.exists(savePath)) {
            return;
        }
        try (InputStream input = Files.newInputStream(savePath)) {
            NbtCompound root = NbtIo.readCompressed(input, NbtSizeTracker.ofUnlimitedBytes());
            NbtList players = root.getList("players").orElseGet(NbtList::new);
            for (int i = 0; i < players.size(); i++) {
                NbtCompound entry = players.getCompound(i).orElseGet(NbtCompound::new);
                UUID uuid = UUID_CODEC.parse(NbtOps.INSTANCE, entry.get("uuid")).getOrThrow();
                PlayerCombatData data = PlayerCombatData.fromNbt(entry.getCompound("data").orElseGet(NbtCompound::new));
                playerData.put(uuid, data);
            }
            NbtList factions = root.getList("entity_factions").orElseGet(NbtList::new);
            for (int i = 0; i < factions.size(); i++) {
                NbtCompound entry = factions.getCompound(i).orElseGet(NbtCompound::new);
                UUID entityUuid = UUID_CODEC.parse(NbtOps.INSTANCE, entry.get("uuid")).getOrThrow();
                String faction = entry.getString("faction").orElse("");
                entityFactions.put(entityUuid, faction);
            }
        } catch (IOException e) {
            throw new IllegalStateException("读取战斗数据失败", e);
        }
    }

    private void save() {
        if (savePath == null) {
            return;
        }
        NbtCompound root = new NbtCompound();
        NbtList players = new NbtList();
        for (Map.Entry<UUID, PlayerCombatData> entry : playerData.entrySet()) {
            NbtCompound playerEntry = new NbtCompound();
            var uuidNbt = UUID_CODEC.encodeStart(NbtOps.INSTANCE, entry.getKey()).getOrThrow();
            playerEntry.put("uuid", uuidNbt);
            playerEntry.put("data", entry.getValue().toNbt());
            players.add(playerEntry);
        }
        NbtList factions = new NbtList();
        for (Map.Entry<UUID, String> entry : entityFactions.entrySet()) {
            NbtCompound factionEntry = new NbtCompound();
            var uuidNbt = UUID_CODEC.encodeStart(NbtOps.INSTANCE, entry.getKey()).getOrThrow();
            factionEntry.put("uuid", uuidNbt);
            factionEntry.putString("faction", entry.getValue());
            factions.add(factionEntry);
        }
        root.put("players", players);
        root.put("entity_factions", factions);
        try {
            Files.createDirectories(savePath.getParent());
            try (OutputStream output = Files.newOutputStream(savePath)) {
                NbtIo.writeCompressed(root, output);
            }
        } catch (IOException e) {
            throw new IllegalStateException("保存战斗数据失败", e);
        }
    }
}
