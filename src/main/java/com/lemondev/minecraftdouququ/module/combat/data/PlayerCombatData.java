package com.lemondev.minecraftdouququ.module.combat.data;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;

public final class PlayerCombatData {
    private BlockPos markStart;
    private MarkArea markedArea;

    public BlockPos markStart() {
        return markStart;
    }

    public void setMarkStart(BlockPos markStart) {
        this.markStart = markStart;
    }

    public MarkArea markedArea() {
        return markedArea;
    }

    public void setMarkedArea(MarkArea markedArea) {
        this.markedArea = markedArea;
    }

    public void reset() {
        markStart = null;
        markedArea = null;
    }

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        if (markStart != null) {
            nbt.put("mark_start", MarkArea.writePos(markStart));
        }
        if (markedArea != null) {
            nbt.put("marked_area", markedArea.toNbt());
        }
        return nbt;
    }

    public static PlayerCombatData fromNbt(NbtCompound nbt) {
        PlayerCombatData data = new PlayerCombatData();
        if (nbt.contains("mark_start")) {
            data.markStart = MarkArea.readPos(nbt.getCompound("mark_start").orElseGet(NbtCompound::new));
        }
        if (nbt.contains("marked_area")) {
            data.markedArea = MarkArea.fromNbt(nbt.getCompound("marked_area").orElseGet(NbtCompound::new));
        }
        return data;
    }
}
