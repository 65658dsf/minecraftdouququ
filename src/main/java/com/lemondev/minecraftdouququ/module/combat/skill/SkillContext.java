package com.lemondev.minecraftdouququ.module.combat.skill;

import com.lemondev.minecraftdouququ.module.combat.data.CombatDataStore;
import com.lemondev.minecraftdouququ.module.combat.data.PlayerCombatData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

public record SkillContext(
        MinecraftServer server,
        ServerPlayerEntity player,
        PlayerCombatData data,
        CombatDataStore dataStore
) {
}
