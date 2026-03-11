package com.lemondev.minecraftdouququ;

import com.lemondev.minecraftdouququ.module.combat.network.CombatNetworking;
import net.fabricmc.api.ClientModInitializer;

public class MinecraftDouququClientMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        CombatNetworking.registerClient();
    }
}
