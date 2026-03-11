package com.lemondev.minecraftdouququ.module.combat.network;

import com.lemondev.minecraftdouququ.module.combat.data.PlayerCombatData;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public final class ClientCombatCache {
    private static final AtomicReference<PlayerCombatData> SELF_DATA = new AtomicReference<>();

    private ClientCombatCache() {
    }

    public static void update(PlayerCombatData data) {
        SELF_DATA.set(data);
    }

    public static Optional<PlayerCombatData> selfData() {
        return Optional.ofNullable(SELF_DATA.get());
    }

    public static void clear() {
        SELF_DATA.set(null);
    }
}
