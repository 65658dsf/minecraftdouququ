package com.lemondev.minecraftdouququ.module.system;

import com.lemondev.minecraftdouququ.MinecraftDouququMod;
import com.lemondev.minecraftdouququ.module.ModModule;

public class SystemModule implements ModModule {
    @Override
    public String name() {
        return "system";
    }

    @Override
    public void initialize() {
        MinecraftDouququMod.LOGGER.info("模块加载: {}", name());
    }
}
