package com.lemondev.minecraftdouququ.module.combat;

import com.lemondev.minecraftdouququ.MinecraftDouququMod;
import com.lemondev.minecraftdouququ.module.combat.command.CombatCommands;
import com.lemondev.minecraftdouququ.module.combat.runtime.CombatRuntime;
import com.lemondev.minecraftdouququ.module.ModModule;

public class CombatModule implements ModModule {
    @Override
    public String name() {
        return "combat";
    }

    @Override
    public void initialize() {
        CombatRuntime.get().initialize();
        CombatCommands.register();
        MinecraftDouququMod.LOGGER.info("模块加载: {}", name());
    }
}
