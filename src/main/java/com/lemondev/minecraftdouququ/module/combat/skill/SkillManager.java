package com.lemondev.minecraftdouququ.module.combat.skill;

import com.lemondev.minecraftdouququ.module.combat.data.CombatDataStore;
import com.lemondev.minecraftdouququ.module.combat.data.PlayerCombatData;
import com.lemondev.minecraftdouququ.module.combat.event.SkillEvents;
import com.lemondev.minecraftdouququ.module.combat.network.CombatNetworking;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;

public final class SkillManager {
    private final Map<Identifier, Skill> skills = new HashMap<>();
    private final CombatDataStore dataStore;

    public SkillManager(CombatDataStore dataStore) {
        this.dataStore = dataStore;
    }

    public void register(Skill skill) {
        skills.put(skill.id(), skill);
    }

    public boolean cast(Identifier skillId, MinecraftServer server, ServerPlayerEntity player) {
        Skill skill = skills.get(skillId);
        if (skill == null) {
            return false;
        }
        PlayerCombatData data = dataStore.getOrCreate(player.getUuid());
        long now = server.getOverworld().getTime();
        if (data.factionSkillCooldownEndTick() > now) {
            return false;
        }
        SkillContext context = new SkillContext(server, player, data, dataStore);
        if (!skill.canCast(context)) {
            return false;
        }
        ActionResult beforeResult = SkillEvents.BEFORE_CAST.invoker().beforeCast(skill, context);
        if (beforeResult == ActionResult.FAIL) {
            return false;
        }
        skill.cast(context);
        long cooldownEndTick = now + skill.cooldownTicks();
        data.setFactionSkillCooldownEndTick(cooldownEndTick);
        dataStore.markDirty();
        SkillEvents.COOLDOWN_APPLIED.invoker().cooldownApplied(skill, context, cooldownEndTick);
        SkillEvents.AFTER_CAST.invoker().afterCast(skill, context);
        CombatNetworking.syncPlayerData(player, data);
        return true;
    }

    public long remainingFactionSkillCooldown(MinecraftServer server, ServerPlayerEntity player) {
        PlayerCombatData data = dataStore.getOrCreate(player.getUuid());
        long now = server.getOverworld().getTime();
        return Math.max(0L, data.factionSkillCooldownEndTick() - now);
    }
}
