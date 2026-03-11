package com.lemondev.minecraftdouququ.module.world;

import com.lemondev.minecraftdouququ.MinecraftDouququMod;
import com.lemondev.minecraftdouququ.module.ModModule;

public class WorldModule implements ModModule {
    @Override
    public String name() {
        return "world";
    }

    @Override
    public void initialize() {
        MinecraftDouququMod.LOGGER.info("模块加载: {}", name());
    }
}
