package com.lemondev.minecraftdouququ.module.combat.faction;

import net.minecraft.util.Formatting;

public enum Faction {
    RED("red", Formatting.RED, "红方"),
    BLUE("blue", Formatting.BLUE, "蓝方");

    private final String id;
    private final Formatting color;
    private final String displayName;

    Faction(String id, Formatting color, String displayName) {
        this.id = id;
        this.color = color;
        this.displayName = displayName;
    }

    public String id() {
        return id;
    }

    public Formatting color() {
        return color;
    }

    public String displayName() {
        return displayName;
    }

    public static Faction fromId(String id) {
        for (Faction faction : values()) {
            if (faction.id.equalsIgnoreCase(id)) {
                return faction;
            }
        }
        return BLUE;
    }
}
