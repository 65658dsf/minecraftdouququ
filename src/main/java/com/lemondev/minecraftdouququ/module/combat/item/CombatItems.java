package com.lemondev.minecraftdouququ.module.combat.item;

import com.lemondev.minecraftdouququ.MinecraftDouququMod;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class CombatItems {
    public static final Item FACTION_BADGE = register("faction_badge", new FactionBadgeItem(new Item.Settings().maxCount(1)));

    private CombatItems() {
    }

    public static void initialize() {
    }

    private static Item register(String path, Item item) {
        return Registry.register(Registries.ITEM, Identifier.of(MinecraftDouququMod.MOD_ID, path), item);
    }
}
