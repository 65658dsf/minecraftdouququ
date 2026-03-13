package com.lemondev.minecraftdouququ.module;

import com.lemondev.minecraftdouququ.module.combat.CombatModule;
import com.lemondev.minecraftdouququ.module.system.SystemModule;
import com.lemondev.minecraftdouququ.module.world.WorldModule;
import java.util.List;

public final class ModuleRegistry {
    private ModuleRegistry() {
    }

    @SuppressWarnings("null")
    public static List<ModModule> createDefaultModules() {
        return List.of(
                new CombatModule(),
                new WorldModule(),
                new SystemModule()
        );
    }
}
