package com.lemondev.minecraftdouququ.module.combat.network;

import com.lemondev.minecraftdouququ.module.combat.data.PlayerCombatData;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;

public final class CombatNetworking {
    private CombatNetworking() {
    }

    public static void registerServer() {
        PayloadTypeRegistry.playS2C().register(SkillSyncPayload.ID, SkillSyncPayload.CODEC);
    }

    public static void registerClient() {
        ClientPlayNetworking.registerGlobalReceiver(SkillSyncPayload.ID, (payload, context) -> {
            PlayerCombatData data = payload.toData();
            context.client().execute(() -> ClientCombatCache.update(data));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientCombatCache.clear());
    }

    public static void syncPlayerData(ServerPlayerEntity player, PlayerCombatData data) {
        ServerPlayNetworking.send(player, SkillSyncPayload.fromData(data));
    }
}
