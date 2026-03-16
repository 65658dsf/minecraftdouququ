package com.lemondev.minecraftdouququ.module.combat.skill.skills;

import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Formatting;

public final class chbs implements mob_skill_handler {
    private static final Map<UUID, Long> RAINBOW_UNTIL = new HashMap<>();
    private static final Map<UUID, DyeColor> ORIGINAL_COLOR = new HashMap<>();
    private static final Map<UUID, Long> DAMAGE_REDUCE_UNTIL = new HashMap<>();

    @Override
    public boolean onTick(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity caster,
            List<LivingEntity> allies,
            List<LivingEntity> enemies,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        return false;
    }

    @Override
    public boolean onStarUp(
            MinecraftServer server,
            SkillCommonFunctions commonFunctions,
            LivingEntity caster,
            List<LivingEntity> allies,
            List<LivingEntity> enemies,
            String effectText,
            String damageFormula,
            long currentTick
    ) {
        if (allies.isEmpty()) {
            return false;
        }
        int seconds = com.lemondev.minecraftdouququ.module.combat.skill.mobs.mob_skill_utils.extractSeconds(effectText, 6);
        int roll = Math.abs(caster.getRandom().nextInt()) % 3;
        boolean affected = false;
        String buffName;
        if (roll == 0) {
            buffName = "伤害减免10%";
        } else if (roll == 1) {
            buffName = "伤害提升10%";
        } else {
            buffName = "攻速提升10%";
        }
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            if (roll == 0) {
                DAMAGE_REDUCE_UNTIL.put(ally.getUuid(), currentTick + seconds * 20L);
            } else if (roll == 1) {
                commonFunctions.applyAttackBuffPercent(ally, 0.1D, seconds, currentTick);
            } else {
                commonFunctions.applyAttackSpeedBuffPercent(ally, 0.1D, seconds, currentTick);
                ally.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, seconds * 20, 0));
            }
            affected = true;
        }
        if (affected) {
            long rainbowEnd = currentTick + seconds * 20L;
            RAINBOW_UNTIL.put(caster.getUuid(), rainbowEnd);
            if (caster instanceof SheepEntity sheep) {
                ORIGINAL_COLOR.put(caster.getUuid(), sheep.getColor());
            }
            server.getPlayerManager().broadcast(
                    Text.literal(caster.getType().getName().getString() + " 的彩虹变色给予了：" + buffName).formatted(Formatting.LIGHT_PURPLE),
                    false);
        }
        return affected;
    }

    public static float applyDamageReduction(LivingEntity target, float damage, long currentTick) {
        Long end = DAMAGE_REDUCE_UNTIL.get(target.getUuid());
        if (end == null) {
            return damage;
        }
        if (currentTick > end) {
            DAMAGE_REDUCE_UNTIL.remove(target.getUuid());
            return damage;
        }
        return Math.max(0.0F, damage * 0.9F);
    }

    public static void tickRainbow(MinecraftServer server, long currentTick) {
        Iterator<Map.Entry<UUID, Long>> iterator = RAINBOW_UNTIL.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Long> entry = iterator.next();
            UUID sheepId = entry.getKey();
            long endTick = entry.getValue();
            SheepEntity sheep = findSheep(server, sheepId);
            if (sheep == null || !sheep.isAlive()) {
                ORIGINAL_COLOR.remove(sheepId);
                iterator.remove();
                continue;
            }
            if (currentTick > endTick) {
                DyeColor original = ORIGINAL_COLOR.remove(sheepId);
                if (original != null) {
                    sheep.setColor(original);
                }
                iterator.remove();
                continue;
            }
            int colorIndex = (int) ((currentTick / 2L) % 16L);
            DyeColor[] colors = DyeColor.values();
            sheep.setColor(colors[Math.floorMod(colorIndex, colors.length)]);
        }
    }

    private static SheepEntity findSheep(MinecraftServer server, UUID uuid) {
        for (ServerWorld world : server.getWorlds()) {
            var entity = world.getEntity(uuid);
            if (entity instanceof SheepEntity sheep) {
                return sheep;
            }
        }
        return null;
    }
}
