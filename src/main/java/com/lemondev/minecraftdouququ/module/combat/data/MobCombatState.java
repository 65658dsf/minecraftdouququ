package com.lemondev.minecraftdouququ.module.combat.data;

import net.minecraft.nbt.NbtCompound;

public final class MobCombatState {
    private int star = 1;
    private int starKillCount;

    public int star() {
        return star;
    }

    public int starKillCount() {
        return starKillCount;
    }

    public void setStar(int star) {
        this.star = Math.max(1, star);
    }

    public void addKill() {
        starKillCount++;
    }

    public void resetKills() {
        starKillCount = 0;
    }

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        nbt.putInt("star", star);
        nbt.putInt("star_kill_count", starKillCount);
        return nbt;
    }

    public static MobCombatState fromNbt(NbtCompound nbt) {
        MobCombatState state = new MobCombatState();
        state.star = Math.max(1, nbt.getInt("star", 1));
        state.starKillCount = Math.max(0, nbt.getInt("star_kill_count", 0));
        return state;
    }
}
