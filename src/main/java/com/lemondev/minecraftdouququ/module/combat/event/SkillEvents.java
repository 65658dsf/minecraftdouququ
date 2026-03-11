package com.lemondev.minecraftdouququ.module.combat.event;

import com.lemondev.minecraftdouququ.module.combat.skill.Skill;
import com.lemondev.minecraftdouququ.module.combat.skill.SkillContext;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.util.ActionResult;

public final class SkillEvents {
    public static final Event<BeforeCast> BEFORE_CAST = EventFactory.createArrayBacked(BeforeCast.class, callbacks -> (skill, context) -> {
        for (BeforeCast callback : callbacks) {
            ActionResult result = callback.beforeCast(skill, context);
            if (result != ActionResult.PASS) {
                return result;
            }
        }
        return ActionResult.PASS;
    });
    public static final Event<AfterCast> AFTER_CAST = EventFactory.createArrayBacked(AfterCast.class, callbacks -> (skill, context) -> {
        for (AfterCast callback : callbacks) {
            callback.afterCast(skill, context);
        }
    });
    public static final Event<CooldownApplied> COOLDOWN_APPLIED = EventFactory.createArrayBacked(CooldownApplied.class, callbacks -> (skill, context, cooldownEndTick) -> {
        for (CooldownApplied callback : callbacks) {
            callback.cooldownApplied(skill, context, cooldownEndTick);
        }
    });

    private SkillEvents() {
    }

    @FunctionalInterface
    public interface BeforeCast {
        ActionResult beforeCast(Skill skill, SkillContext context);
    }

    @FunctionalInterface
    public interface AfterCast {
        void afterCast(Skill skill, SkillContext context);
    }

    @FunctionalInterface
    public interface CooldownApplied {
        void cooldownApplied(Skill skill, SkillContext context, long cooldownEndTick);
    }
}
