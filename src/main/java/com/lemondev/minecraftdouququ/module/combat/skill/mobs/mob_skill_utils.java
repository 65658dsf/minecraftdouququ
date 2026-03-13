package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.lemondev.minecraftdouququ.module.combat.runtime.CombatRuntime;
import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public final class mob_skill_utils {
    private static final Pattern PERCENT_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)%");
    private static final Pattern SECOND_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)秒");
    private static final Pattern NUMBER_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)");
    private static final Map<UUID, Long> LAST_BROADCAST_TICK = new ConcurrentHashMap<>();
    private static final Set<RegistryEntry<StatusEffect>> NEGATIVE_EFFECTS = Set.of(
            StatusEffects.SLOWNESS,
            StatusEffects.MINING_FATIGUE,
            StatusEffects.WEAKNESS,
            StatusEffects.BLINDNESS,
            StatusEffects.POISON,
            StatusEffects.WITHER,
            StatusEffects.NAUSEA,
            StatusEffects.DARKNESS);

    private mob_skill_utils() {
    }

    public static void broadcast(MinecraftServer server, LivingEntity caster, String skillName, Formatting color) {
        boolean passiveContext = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
                .walk(stream -> stream.anyMatch(frame ->
                        "beforePhysicalDamage".equals(frame.getMethodName())
                                || "onAllySkillCast".equals(frame.getMethodName())));
        if (passiveContext) {
            return;
        }
        LAST_BROADCAST_TICK.put(caster.getUuid(), caster.getEntityWorld().getTime());
        String casterName = caster.getType().getName().getString();
        server.getPlayerManager().broadcast(Text.literal(casterName + " 释放了技能【" + skillName + "】").formatted(color), false);
    }

    public static boolean hasBroadcastedOnTick(LivingEntity caster, long tick) {
        return LAST_BROADCAST_TICK.getOrDefault(caster.getUuid(), Long.MIN_VALUE) == tick;
    }

    public static float withStarCoefficient(LivingEntity source, float rawDamage) {
        int star = Math.max(1, CombatRuntime.get().getEntityStar(source.getUuid()));
        return Math.max(1.0F, rawDamage * star * 0.5F);
    }

    public static boolean clearNegative(LivingEntity entity) {
        boolean cleaned = false;
        for (RegistryEntry<StatusEffect> effect : NEGATIVE_EFFECTS) {
            if (entity.removeStatusEffect(effect)) {
                cleaned = true;
            }
        }
        if (entity.isOnFire()) {
            entity.extinguish();
            cleaned = true;
        }
        return cleaned;
    }

    public static LivingEntity findNearestEnemy(LivingEntity caster, List<LivingEntity> enemies) {
        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            double d = caster.squaredDistanceTo(enemy);
            if (d < best) {
                best = d;
                nearest = enemy;
            }
        }
        return nearest;
    }

    public static LivingEntity findLowestHealth(List<LivingEntity> allies) {
        LivingEntity best = null;
        double bestRatio = Double.MAX_VALUE;
        for (LivingEntity ally : allies) {
            if (!ally.isAlive()) {
                continue;
            }
            double ratio = ally.getHealth() / Math.max(1.0D, ally.getMaxHealth());
            if (ratio < bestRatio) {
                bestRatio = ratio;
                best = ally;
            }
        }
        return best;
    }

    public static double extractPercent(String text, double fallback) {
        Matcher matcher = PERCENT_PATTERN.matcher(text);
        if (matcher.find()) {
            return Double.parseDouble(matcher.group(1));
        }
        return fallback;
    }

    public static int extractSeconds(String text, int fallback) {
        Matcher matcher = SECOND_PATTERN.matcher(text);
        if (matcher.find()) {
            return Math.max(1, (int) Math.round(Double.parseDouble(matcher.group(1))));
        }
        return fallback;
    }

    public static double extractNumber(String text, double fallback) {
        Matcher matcher = NUMBER_PATTERN.matcher(text);
        if (matcher.find()) {
            return Double.parseDouble(matcher.group(1));
        }
        return fallback;
    }

    public static boolean applyEffectText(
            SkillCommonFunctions commonFunctions,
            LivingEntity caster,
            List<LivingEntity> allies,
            LivingEntity enemy,
            String effectText,
            long currentTick
    ) {
        boolean applied = false;
        int seconds = extractSeconds(effectText, 4);
        double percent = extractPercent(effectText, 20.0D) / 100.0D;
        if (effectText.contains("每秒恢复")) {
            double healValue = extractNumber(effectText, 3.0D);
            if (effectText.contains("%")) {
                for (LivingEntity ally : allies) {
                    commonFunctions.applyHealPerSecond(ally, ally.getMaxHealth() * percent, seconds, currentTick);
                    applied = true;
                }
            } else {
                for (LivingEntity ally : allies) {
                    commonFunctions.applyHealPerSecond(ally, healValue, seconds, currentTick);
                    applied = true;
                }
            }
        }
        if (effectText.contains("恢复")) {
            LivingEntity target = findLowestHealth(allies);
            if (target != null) {
                target.heal((float) (target.getMaxHealth() * percent));
                applied = true;
            }
        }
        if (effectText.contains("攻击力提升") || effectText.contains("伤害提升")) {
            for (LivingEntity ally : allies) {
                commonFunctions.applyAttackBuffPercent(ally, percent, seconds, currentTick);
                applied = true;
            }
        }
        if (effectText.contains("攻速提升") || effectText.contains("攻击速度提升")) {
            for (LivingEntity ally : allies) {
                commonFunctions.applyAttackSpeedBuffPercent(ally, percent, seconds);
                applied = true;
            }
        }
        if (effectText.contains("移动速度提升") || effectText.contains("加速")) {
            int amp = Math.max(0, (int) Math.round(extractPercent(effectText, 20.0D) / 20.0D) - 1);
            for (LivingEntity ally : allies) {
                ally.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, seconds * 20, amp));
                applied = true;
            }
        }
        if (effectText.contains("防御力提升") || effectText.contains("减伤")) {
            int amp = Math.max(0, (int) Math.round(extractPercent(effectText, 20.0D) / 20.0D) - 1);
            for (LivingEntity ally : allies) {
                ally.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, seconds * 20, amp));
                applied = true;
            }
        }
        if (effectText.contains("护盾") || effectText.contains("生命上限")) {
            double p = percent > 0.0D ? percent : 0.2D;
            for (LivingEntity ally : allies) {
                commonFunctions.applyTemporaryMaxHealthPercent(ally, p, seconds, currentTick);
                applied = true;
            }
        }
        if (effectText.contains("清除") && effectText.contains("负面状态")) {
            for (LivingEntity ally : allies) {
                clearNegative(ally);
                applied = true;
            }
        }
        if (enemy != null && (effectText.contains("造成伤害") || effectText.contains("冲撞") || effectText.contains("雷击") || effectText.contains("啮咬"))) {
            var attackAttr = caster.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            float base = (float) Math.max(1.0D, attackAttr != null ? attackAttr.getValue() : 1.0D);
            float factor = (float) (extractPercent(effectText, 100.0D) / 100.0D);
            float damage = factor > 0.0F ? base * factor : base;
            if (enemy.getEntityWorld() instanceof ServerWorld enemyWorld) {
                enemy.damage(enemyWorld, caster.getDamageSources().mobAttack(caster), withStarCoefficient(caster, Math.max(1.0F, damage)));
                applied = true;
            }
        }
        if (enemy != null && effectText.contains("减速")) {
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, seconds * 20, 1));
            applied = true;
        }
        if (enemy != null && (effectText.contains("眩晕") || effectText.contains("恐惧") || effectText.contains("无法攻击") || effectText.contains("定身"))) {
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, seconds * 20, 10));
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, seconds * 20, 2));
            applied = true;
        }
        if (enemy != null && effectText.contains("中毒")) {
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, seconds * 20, 0));
            applied = true;
        }
        if (enemy != null && effectText.contains("致盲")) {
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, seconds * 20, 0));
            applied = true;
        }
        return applied;
    }
}
