package com.lemondev.minecraftdouququ.module.combat.network;

import com.lemondev.minecraftdouququ.module.combat.data.PlayerCombatData;
import com.lemondev.minecraftdouququ.module.combat.item.CombatItems;
import com.lemondev.minecraftdouququ.module.combat.runtime.CombatRuntime;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.HitResult;

@SuppressWarnings("null")
public final class CombatNetworking {
    private CombatNetworking() {
    }

    public static void registerServer() {
        PayloadTypeRegistry.playS2C().register(SkillSyncPayload.ID, SkillSyncPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(StartDuelPayload.ID, StartDuelPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(StartDuelPayload.ID, (payload, context) -> context.server().execute(() -> {
            if (context.player().isSneaking() && context.player().getMainHandStack().isOf(CombatItems.FACTION_BADGE)) {
                CombatRuntime.get().startDuel(context.player());
            }
        }));
    }

    public static void registerClient() {
        ClientPlayNetworking.registerGlobalReceiver(SkillSyncPayload.ID, (payload, context) -> {
            PlayerCombatData data = payload.toData();
            context.client().execute(() -> ClientCombatCache.update(data));
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.options == null || !client.player.isSneaking()) {
                return;
            }
            if (!client.player.getMainHandStack().isOf(CombatItems.FACTION_BADGE)) {
                return;
            }
            while (client.options.attackKey.wasPressed()) {
                HitResult.Type targetType = client.crosshairTarget == null ? HitResult.Type.MISS : client.crosshairTarget.getType();
                if (targetType == HitResult.Type.MISS) {
                    ClientPlayNetworking.send(StartDuelPayload.INSTANCE);
                }
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientCombatCache.clear());
    }

    public static void syncPlayerData(ServerPlayerEntity player, PlayerCombatData data) {
        ServerPlayNetworking.send(player, SkillSyncPayload.fromData(data));
    }
}
