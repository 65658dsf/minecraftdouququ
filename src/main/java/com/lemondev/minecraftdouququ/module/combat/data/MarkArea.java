package com.lemondev.minecraftdouququ.module.combat.data;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;

public record MarkArea(BlockPos min, BlockPos max) {
    public static MarkArea between(BlockPos a, BlockPos b) {
        BlockPos min = new BlockPos(
                Math.min(a.getX(), b.getX()),
                Math.min(a.getY(), b.getY()),
                Math.min(a.getZ(), b.getZ())
        );
        BlockPos max = new BlockPos(
                Math.max(a.getX(), b.getX()),
                Math.max(a.getY(), b.getY()),
                Math.max(a.getZ(), b.getZ())
        );
        return new MarkArea(min, max);
    }

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        nbt.put("min", writePos(min));
        nbt.put("max", writePos(max));
        return nbt;
    }

    public static MarkArea fromNbt(NbtCompound nbt) {
        NbtCompound min = nbt.getCompound("min").orElseGet(NbtCompound::new);
        NbtCompound max = nbt.getCompound("max").orElseGet(NbtCompound::new);
        return new MarkArea(readPos(min), readPos(max));
    }

    public static NbtCompound writePos(BlockPos pos) {
        NbtCompound nbt = new NbtCompound();
        nbt.putInt("x", pos.getX());
        nbt.putInt("y", pos.getY());
        nbt.putInt("z", pos.getZ());
        return nbt;
    }

    public static BlockPos readPos(NbtCompound nbt) {
        return new BlockPos(
                nbt.getInt("x").orElse(0),
                nbt.getInt("y").orElse(0),
                nbt.getInt("z").orElse(0)
        );
    }
}
