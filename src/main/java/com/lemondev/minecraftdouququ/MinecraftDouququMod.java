package com.lemondev.minecraftdouququ;

import com.lemondev.minecraftdouququ.module.ModuleRegistry;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MinecraftDouququMod implements ModInitializer {
    public static final String MOD_ID = "minecraftdouququ";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ModuleRegistry.createDefaultModules().forEach(module -> {
            module.initialize();
            LOGGER.info("模块注册完成: {}", module.name());
        });
        LOGGER.info("MinecraftDouququ 模组已加载");
    }
}
