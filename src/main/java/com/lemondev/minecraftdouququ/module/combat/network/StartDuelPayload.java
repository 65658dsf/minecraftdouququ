package com.lemondev.minecraftdouququ.module.combat.network;

import com.lemondev.minecraftdouququ.MinecraftDouququMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record StartDuelPayload() implements CustomPayload {
    public static final StartDuelPayload INSTANCE = new StartDuelPayload();
    public static final Id<StartDuelPayload> ID = new Id<>(Identifier.of(MinecraftDouququMod.MOD_ID, "start_duel"));
    public static final PacketCodec<RegistryByteBuf, StartDuelPayload> CODEC = CustomPayload.codecOf(StartDuelPayload::write, StartDuelPayload::read);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    private void write(RegistryByteBuf buf) {
    }

    private static StartDuelPayload read(RegistryByteBuf buf) {
        return INSTANCE;
    }
}
