package com.lemondev.minecraftdouququ.module.combat.network;

import com.lemondev.minecraftdouququ.MinecraftDouququMod;
import com.lemondev.minecraftdouququ.module.combat.data.MarkArea;
import com.lemondev.minecraftdouququ.module.combat.data.PlayerCombatData;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

public record SkillSyncPayload(long factionSkillCooldownEndTick, boolean hasMarkStart, BlockPos markStart, boolean hasMarkedArea, BlockPos areaMin, BlockPos areaMax) implements CustomPayload {
    public static final Id<SkillSyncPayload> ID = new Id<>(Identifier.of(MinecraftDouququMod.MOD_ID, "skill_sync"));
    public static final PacketCodec<RegistryByteBuf, SkillSyncPayload> CODEC = CustomPayload.codecOf(SkillSyncPayload::write, SkillSyncPayload::read);

    public static SkillSyncPayload fromData(PlayerCombatData data) {
        BlockPos markStart = data.markStart();
        MarkArea area = data.markedArea();
        return new SkillSyncPayload(
                data.factionSkillCooldownEndTick(),
                markStart != null,
                markStart,
                area != null,
                area != null ? area.min() : BlockPos.ORIGIN,
                area != null ? area.max() : BlockPos.ORIGIN
        );
    }

    public PlayerCombatData toData() {
        PlayerCombatData data = new PlayerCombatData();
        data.setFactionSkillCooldownEndTick(factionSkillCooldownEndTick);
        data.setMarkStart(hasMarkStart ? markStart : null);
        data.setMarkedArea(hasMarkedArea ? new MarkArea(areaMin, areaMax) : null);
        return data;
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    private void write(RegistryByteBuf buf) {
        buf.writeVarLong(factionSkillCooldownEndTick);
        buf.writeBoolean(hasMarkStart);
        if (hasMarkStart) {
            buf.writeBlockPos(markStart);
        }
        buf.writeBoolean(hasMarkedArea);
        if (hasMarkedArea) {
            buf.writeBlockPos(areaMin);
            buf.writeBlockPos(areaMax);
        }
    }

    private static SkillSyncPayload read(RegistryByteBuf buf) {
        long cooldownEndTick = buf.readVarLong();
        boolean hasMarkStart = buf.readBoolean();
        BlockPos markStart = hasMarkStart ? buf.readBlockPos() : BlockPos.ORIGIN;
        boolean hasMarkedArea = buf.readBoolean();
        BlockPos areaMin = hasMarkedArea ? buf.readBlockPos() : BlockPos.ORIGIN;
        BlockPos areaMax = hasMarkedArea ? buf.readBlockPos() : BlockPos.ORIGIN;
        return new SkillSyncPayload(cooldownEndTick, hasMarkStart, markStart, hasMarkedArea, areaMin, areaMax);
    }
}
