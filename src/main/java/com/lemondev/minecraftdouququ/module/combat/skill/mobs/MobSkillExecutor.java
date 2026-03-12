package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lemondev.minecraftdouququ.MinecraftDouququMod;
import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

public final class MobSkillExecutor {
    private static final Pattern PERCENT_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)%");
    private static final Pattern SECOND_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)秒");
    private static final Pattern NUMBER_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)");
    private final SkillCommonFunctions commonFunctions = new SkillCommonFunctions();
    private final Map<Identifier, List<SkillDefinition>> mobSkills = new HashMap<>();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Map<UUID, Integer> lifeShieldCounter = new HashMap<>();

    public void initialize() {
        mobSkills.clear();
        Optional<Path> root = FabricLoader.getInstance()
                .getModContainer(MinecraftDouququMod.MOD_ID)
                .flatMap(container -> container.findPath("assets/" + MinecraftDouququMod.MOD_ID + "/data/mobs"));
        if (root.isEmpty()) {
            return;
        }
        try (Stream<Path> files = Files.walk(root.get())) {
            for (Path path : (Iterable<Path>) files.filter(file -> file.toString().endsWith(".json"))::iterator) {
                String fileName = path.getFileName().toString();
                int code = parseMobCode(fileName);
                if (code < 2 || code > 33) {
                    continue;
                }
                try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                    JsonObject rootObj = JsonParser.parseReader(reader).getAsJsonObject();
                    Identifier mobId = normalizeMobId(getString(rootObj, "id", ""));
                    if (mobId == null) {
                        continue;
                    }
                    List<SkillDefinition> defs = parseSkillDefinitions(rootObj.getAsJsonArray("skills"));
                    mobSkills.put(mobId, defs);
                } catch (Exception e) {
                    MinecraftDouququMod.LOGGER.warn("读取技能配置失败: {}", path, e);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("加载生物技能失败", e);
        }
    }

    public void tickGlobal(long currentTick) {
        commonFunctions.tick(currentTick);
    }

    public boolean tickActiveSkills(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, LivingEntity enemy, long currentTick) {
        List<SkillDefinition> definitions = getSkills(caster);
        boolean casted = false;
        for (SkillDefinition definition : definitions) {
            if (!"主动".equals(definition.type()) || !definition.trigger().contains("自动触发")) {
                continue;
            }
            String cdKey = cooldownKey(caster, definition.name());
            long next = cooldowns.getOrDefault(cdKey, 0L);
            if (currentTick < next) {
                continue;
            }
            if (applyEffectByText(caster, allies, enemy, definition.effect(), currentTick)) {
                cooldowns.put(cdKey, currentTick + (long) Math.max(1, definition.cooldown()) * 20L);
                broadcast(server, caster, definition.name(), Formatting.AQUA);
                casted = true;
            }
        }
        return casted;
    }

    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        List<SkillDefinition> definitions = getSkills(target);
        for (SkillDefinition definition : definitions) {
            if (!"被动".equals(definition.type())) {
                continue;
            }
            if (definition.trigger().contains("常驻") && definition.effect().contains("闪避率提升")) {
                double chance = extractPercent(definition.effect(), 20.0D) / 100.0D;
                if (target.getRandom().nextDouble() < chance) {
                    broadcast(server, target, definition.name(), Formatting.YELLOW);
                    return true;
                }
            }
            if (definition.trigger().contains("受击时") && definition.effect().contains("概率")) {
                double chance = extractPercent(definition.effect(), 20.0D) / 100.0D;
                if (target.getRandom().nextDouble() < chance) {
                    applyEffectByText(target, allies, attacker, definition.effect(), currentTick);
                    broadcast(server, target, definition.name(), Formatting.YELLOW);
                }
            }
            if (definition.trigger().contains("致死时") && definition.effect().contains("抵挡致死伤害")) {
                if (target.getHealth() > incomingDamage) {
                    continue;
                }
                int used = lifeShieldCounter.getOrDefault(target.getUuid(), 0);
                int maxCount = (int) Math.max(1.0D, extractNumber(definition.effect(), 9.0D));
                if (used >= maxCount) {
                    continue;
                }
                lifeShieldCounter.put(target.getUuid(), used + 1);
                target.setHealth(Math.max(1.0F, target.getMaxHealth() * 0.3F));
                commonFunctions.applyAttackBuffPercent(target, -0.1D, 9999, currentTick);
                commonFunctions.applyTemporaryMaxHealthPercent(target, -0.1D, 9999, currentTick);
                broadcast(server, target, definition.name(), Formatting.GOLD);
                return true;
            }
        }
        return false;
    }

    public boolean onStarUp(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, List<LivingEntity> enemies, long currentTick) {
        List<SkillDefinition> definitions = getSkills(caster);
        boolean casted = false;
        for (SkillDefinition definition : definitions) {
            if (!"被动".equals(definition.type()) || !definition.trigger().contains("升星时")) {
                continue;
            }
            applyEffectByText(caster, allies, findEnemy(caster, enemies), definition.effect(), currentTick);
            if (definition.effect().contains("使所有敌方单位") || definition.effect().contains("敌人")) {
                applyEffectOnEnemies(definition.effect(), enemies);
            }
            broadcast(server, caster, definition.name(), Formatting.LIGHT_PURPLE);
            casted = true;
        }
        return casted;
    }

    public void onAllySkillCast(MinecraftServer server, LivingEntity allyCaster, LivingEntity allyTarget, List<LivingEntity> allies, long currentTick) {
        for (LivingEntity ally : allies) {
            if (!ally.isAlive() || ally == allyCaster) {
                continue;
            }
            List<SkillDefinition> definitions = getSkills(ally);
            for (SkillDefinition definition : definitions) {
                if (!definition.trigger().contains("友军释放技能时")) {
                    continue;
                }
                applyEffectByText(ally, allies, allyTarget, definition.effect(), currentTick);
                broadcast(server, ally, definition.name(), Formatting.BLUE);
            }
        }
    }

    private void applyEffectOnEnemies(String effectText, List<LivingEntity> enemies) {
        int seconds = extractSeconds(effectText, 2);
        if (effectText.contains("致盲")) {
            for (LivingEntity enemy : enemies) {
                enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, seconds * 20, 0));
            }
        }
        if (effectText.contains("定身") || effectText.contains("无法移动")) {
            for (LivingEntity enemy : enemies) {
                enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, seconds * 20, 10));
            }
        }
    }

    private boolean applyEffectByText(LivingEntity caster, List<LivingEntity> allies, LivingEntity enemy, String effectText, long currentTick) {
        boolean applied = false;
        int seconds = extractSeconds(effectText, 4);
        double percent = extractPercent(effectText, 20.0D) / 100.0D;

        if (effectText.contains("每秒恢复")) {
            double healValue = extractNumber(effectText, 3.0D);
            if (effectText.contains("%")) {
                for (LivingEntity ally : allies) {
                    double heal = ally.getMaxHealth() * (extractPercent(effectText, 5.0D) / 100.0D);
                    commonFunctions.applyHealPerSecond(ally, heal, seconds, currentTick);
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
            double healPercent = extractPercent(effectText, 15.0D);
            if (healPercent > 0.0D) {
                LivingEntity target = findLowestHealth(allies, caster);
                float heal = (float) (target.getMaxHealth() * (healPercent / 100.0D));
                target.heal(heal);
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
            int amplifier = Math.max(0, (int) Math.round(extractPercent(effectText, 20.0D) / 20.0D) - 1);
            for (LivingEntity ally : allies) {
                ally.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, seconds * 20, amplifier));
                applied = true;
            }
        }
        if (effectText.contains("防御力提升") || effectText.contains("减伤")) {
            int amplifier = Math.max(0, (int) Math.round(extractPercent(effectText, 20.0D) / 20.0D) - 1);
            for (LivingEntity ally : allies) {
                ally.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, seconds * 20, amplifier));
                applied = true;
            }
        }
        if (effectText.contains("护盾") || effectText.contains("生命上限")) {
            for (LivingEntity ally : allies) {
                commonFunctions.applyTemporaryMaxHealthPercent(ally, percent > 0.0D ? percent : 0.2D, seconds, currentTick);
                applied = true;
            }
        }
        if (effectText.contains("清除") && effectText.contains("负面状态")) {
            for (LivingEntity ally : allies) {
                ally.clearStatusEffects();
                applied = true;
            }
        }
        if (enemy != null && (effectText.contains("造成伤害") || effectText.contains("冲撞") || effectText.contains("雷击") || effectText.contains("啮咬"))) {
            float base = (float) Math.max(1.0D, caster.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.ATTACK_DAMAGE));
            float factor = (float) (extractPercent(effectText, 100.0D) / 100.0D);
            float damage = factor > 0.0F ? base * factor : base;
            if (damage < 1.0F) {
                damage = 1.0F;
            }
            if (enemy.getEntityWorld() instanceof net.minecraft.server.world.ServerWorld enemyWorld) {
                enemy.damage(enemyWorld, caster.getDamageSources().mobAttack(caster), damage);
                applied = true;
            }
        }
        if (enemy != null && effectText.contains("减速")) {
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, seconds * 20, 1));
            applied = true;
        }
        if (enemy != null && (effectText.contains("眩晕") || effectText.contains("恐惧") || effectText.contains("无法攻击"))) {
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, seconds * 20, 10));
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, seconds * 20, 2));
            applied = true;
        }
        if (enemy != null && effectText.contains("中毒")) {
            enemy.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, seconds * 20, 0));
            applied = true;
        }
        return applied;
    }

    private void broadcast(MinecraftServer server, LivingEntity caster, String skillName, Formatting color) {
        String casterName = caster.getType().getName().getString();
        server.getPlayerManager().broadcast(Text.literal(casterName + " 释放了技能【" + skillName + "】").formatted(color), false);
    }

    private List<SkillDefinition> getSkills(LivingEntity entity) {
        Identifier id = Registries.ENTITY_TYPE.getId(entity.getType());
        return mobSkills.getOrDefault(id, List.of());
    }

    private LivingEntity findLowestHealth(List<LivingEntity> allies, LivingEntity fallback) {
        LivingEntity best = fallback;
        double bestRatio = 2.0D;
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

    private LivingEntity findEnemy(LivingEntity caster, List<LivingEntity> enemies) {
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

    private String cooldownKey(LivingEntity entity, String skillName) {
        return entity.getUuidAsString() + "|" + skillName;
    }

    private List<SkillDefinition> parseSkillDefinitions(JsonArray skills) {
        List<SkillDefinition> defs = new ArrayList<>();
        if (skills == null) {
            return defs;
        }
        for (JsonElement element : skills) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject obj = element.getAsJsonObject();
            defs.add(new SkillDefinition(
                    getString(obj, "name", "未知技能"),
                    getString(obj, "type", ""),
                    getString(obj, "triggerCondition", ""),
                    getInt(obj, "cooldown", 0),
                    getString(obj, "effect", "")));
        }
        return defs;
    }

    private int parseMobCode(String fileName) {
        try {
            int split = fileName.indexOf('_');
            if (split <= 0) {
                return -1;
            }
            return Integer.parseInt(fileName.substring(0, split));
        } catch (Exception e) {
            return -1;
        }
    }

    private Identifier normalizeMobId(String raw) {
        Identifier parsed = Identifier.tryParse(raw);
        if (parsed == null) {
            return null;
        }
        if ("mob".equals(parsed.getNamespace())) {
            return Identifier.of("minecraft", parsed.getPath());
        }
        if ("minecraft".equals(parsed.getNamespace()) && parsed.getPath().startsWith("mob_")) {
            return Identifier.of("minecraft", parsed.getPath().substring(4));
        }
        return parsed;
    }

    private static String getString(JsonObject obj, String key, String fallback) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) {
            return fallback;
        }
        return obj.get(key).getAsString();
    }

    private static int getInt(JsonObject obj, String key, int fallback) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) {
            return fallback;
        }
        return obj.get(key).getAsInt();
    }

    private double extractPercent(String text, double fallback) {
        Matcher matcher = PERCENT_PATTERN.matcher(text);
        if (matcher.find()) {
            return Double.parseDouble(matcher.group(1));
        }
        return fallback;
    }

    private int extractSeconds(String text, int fallback) {
        Matcher matcher = SECOND_PATTERN.matcher(text);
        if (matcher.find()) {
            return Math.max(1, (int) Math.round(Double.parseDouble(matcher.group(1))));
        }
        return fallback;
    }

    private double extractNumber(String text, double fallback) {
        Matcher matcher = NUMBER_PATTERN.matcher(text);
        if (matcher.find()) {
            return Double.parseDouble(matcher.group(1));
        }
        return fallback;
    }

    private record SkillDefinition(String name, String type, String trigger, int cooldown, String effect) {
    }
}
