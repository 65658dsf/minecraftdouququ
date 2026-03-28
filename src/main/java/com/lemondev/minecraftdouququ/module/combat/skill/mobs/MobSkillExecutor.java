package com.lemondev.minecraftdouququ.module.combat.skill.mobs;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lemondev.minecraftdouququ.MinecraftDouququMod;
import com.lemondev.minecraftdouququ.module.combat.attribute.DodgeRate;
import com.lemondev.minecraftdouququ.module.combat.skill.SkillCommonFunctions;
import com.lemondev.minecraftdouququ.module.combat.skill.skills.*;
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
    private final Map<Identifier, mob_skill_unit> mobUnits = new HashMap<>();
    private final Map<Identifier, List<SkillDefinition>> mobSkills = new HashMap<>();
    private final Map<String, mob_skill_handler> skillHandlers = new HashMap<>();
    private final Map<String, SkillDefinition> skillDefinitionsById = new HashMap<>();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Map<UUID, Integer> lifeShieldCounter = new HashMap<>();

    public void initialize() {
        mobSkills.clear();
        skillDefinitionsById.clear();
        initializeUnits();
        initializeSkillHandlers();
        Optional<Path> root = FabricLoader.getInstance()
                .getModContainer(MinecraftDouququMod.MOD_ID)
                .flatMap(container -> container.findPath("assets/" + MinecraftDouququMod.MOD_ID + "/data/mobs"));
        if (root.isEmpty()) {
            return;
        }
        try (Stream<Path> files = Files.walk(root.get())) {
            for (Path path : (Iterable<Path>) files.filter(file -> file.toString().endsWith(".json"))::iterator) {
                try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                    JsonObject rootObj = JsonParser.parseReader(reader).getAsJsonObject();
                    Identifier mobId = normalizeMobId(getString(rootObj, "id", ""));
                    if (mobId == null) {
                        continue;
                    }
                    List<SkillDefinition> defs = parseSkillDefinitions(rootObj.getAsJsonArray("skills"));
                    mobSkills.put(mobId, defs);
                    for (SkillDefinition def : defs) {
                        if (def.id() == null || def.id().isBlank()) {
                            continue;
                        }
                        skillDefinitionsById.putIfAbsent(def.id(), def);
                    }
                } catch (Exception e) {
                    MinecraftDouququMod.LOGGER.warn("读取技能配置失败: {}", path, e);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("加载生物技能失败", e);
        }
    }

    public void tickGlobal(MinecraftServer server, long currentTick) {
        commonFunctions.tick(currentTick);
        summon_tracker.tick(server, currentTick);
        whcz.tickCharges(server, currentTick);
        chbs.tickRainbow(server, currentTick);
        tsyj.tickAuras(server, currentTick);
        jsmy.tickAuras(server, currentTick);
    }

    public boolean tickActiveSkills(MinecraftServer server, LivingEntity caster, List<LivingEntity> allies, LivingEntity enemy, long currentTick) {
        Identifier casterId = Registries.ENTITY_TYPE.getId(caster.getType());
        mob_skill_unit unit = mobUnits.get(casterId);
        if (unit != null) {
            List<LivingEntity> enemies = enemy == null ? List.of() : List.of(enemy);
            unit.tickPassive(caster, currentTick);
            return unit.tryActive(server, caster, allies, enemies, currentTick);
        }
        List<SkillDefinition> definitions = getSkills(caster);
        for (SkillDefinition definition : definitions) {
            if (!definition.trigger().contains("常驻")
                    && !definition.trigger().contains("未攻击时")
                    && !definition.trigger().contains("未受击时")) {
                continue;
            }
            mob_skill_handler handler = skillHandlers.get(definition.id());
            if (handler != null) {
                handler.onTick(server, commonFunctions, caster, allies, enemy == null ? List.of() : List.of(enemy), definition.effect(), definition.damageFormula(), currentTick);
            }
        }
        boolean casted = false;
        for (SkillDefinition definition : definitions) {
            if (!"主动".equals(definition.type()) || !definition.trigger().contains("自动触发")) {
                continue;
            }
            String cdKey = cooldownKey(caster, skillKey(definition));
            long next = cooldowns.getOrDefault(cdKey, 0L);
            if (currentTick < next) {
                continue;
            }
            boolean success;
            mob_skill_handler handler = skillHandlers.get(definition.id());
            if (handler != null) {
                success = handler.onActive(server, commonFunctions, caster, allies, enemy, definition.effect(), definition.damageFormula(), currentTick);
            } else {
                success = applyEffectByText(caster, allies, enemy, definition.effect(), currentTick);
            }
            if (success) {
                cooldowns.put(cdKey, currentTick + (long) Math.max(1, definition.cooldown()) * 20L);
                broadcast(server, caster, definition.name(), Formatting.AQUA);
                casted = true;
            }
        }
        return casted;
    }

    public boolean beforePhysicalDamage(MinecraftServer server, LivingEntity target, LivingEntity attacker, float incomingDamage, List<LivingEntity> allies, long currentTick) {
        Identifier targetId = Registries.ENTITY_TYPE.getId(target.getType());
        mob_skill_unit unit = mobUnits.get(targetId);
        if (unit != null) {
            return unit.beforePhysicalDamage(server, target, attacker, incomingDamage, allies, currentTick);
        }
        List<SkillDefinition> definitions = getSkills(target);
        for (SkillDefinition definition : definitions) {
            boolean hitTriggered = definition.trigger().contains("受击时") || definition.trigger().contains("生命低于");
            if (!"被动".equals(definition.type()) && !hitTriggered) {
                continue;
            }
            mob_skill_handler handler = skillHandlers.get(definition.id());
            if (handler != null) {
                if (handler.onBeforePhysicalDamage(server, commonFunctions, target, attacker, incomingDamage, allies, definition.effect(), definition.damageFormula(), currentTick)) {
                    if (definition.trigger().contains("受击时")) {
                        broadcast(server, target, definition.name(), Formatting.YELLOW);
                        continue;
                    }
                    if (shouldBroadcastBeforeDamage(definition)) {
                        broadcast(server, target, definition.name(), Formatting.YELLOW);
                    }
                    return true;
                }
                continue;
            }
            if (definition.trigger().contains("常驻") && definition.effect().contains("闪避率提升")) {
                if (DodgeRate.roll(target, definition.effect(), 20.0D)) {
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
        Identifier casterId = Registries.ENTITY_TYPE.getId(caster.getType());
        mob_skill_unit unit = mobUnits.get(casterId);
        if (unit != null) {
            boolean casted = unit.onStarUp(server, caster, allies, enemies, currentTick);
            if (casted && !mob_skill_utils.hasBroadcastedOnTick(caster, currentTick)) {
                broadcastStarUpFromDefinition(server, caster);
            }
            return casted;
        }
        List<SkillDefinition> definitions = getSkills(caster);
        boolean casted = false;
        for (SkillDefinition definition : definitions) {
            if (!"被动".equals(definition.type()) || !definition.trigger().contains("升星时")) {
                continue;
            }
            mob_skill_handler handler = skillHandlers.get(definition.id());
            if (handler != null) {
                if (handler.onStarUp(server, commonFunctions, caster, allies, enemies, definition.effect(), definition.damageFormula(), currentTick)) {
                    broadcast(server, caster, definition.name(), Formatting.LIGHT_PURPLE);
                    casted = true;
                }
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

    private void broadcastStarUpFromDefinition(MinecraftServer server, LivingEntity caster) {
        for (SkillDefinition definition : getSkills(caster)) {
            if ("被动".equals(definition.type()) && definition.trigger().contains("升星时")) {
                broadcast(server, caster, definition.name(), Formatting.LIGHT_PURPLE);
                return;
            }
        }
    }

    public void onAllySkillCast(MinecraftServer server, LivingEntity allyCaster, LivingEntity allyTarget, List<LivingEntity> allies, long currentTick) {
        for (LivingEntity ally : allies) {
            if (!ally.isAlive() || ally == allyCaster) {
                continue;
            }
            Identifier allyId = Registries.ENTITY_TYPE.getId(ally.getType());
            mob_skill_unit unit = mobUnits.get(allyId);
            if (unit != null) {
                unit.onAllySkillCast(server, allyCaster, allyTarget, allies, currentTick);
                continue;
            }
            List<SkillDefinition> definitions = getSkills(ally);
            for (SkillDefinition definition : definitions) {
                if (!definition.trigger().contains("友军释放技能时")) {
                    continue;
                }
                mob_skill_handler handler = skillHandlers.get(definition.id());
                if (handler != null) {
                    handler.onAllySkillCast(server, commonFunctions, ally, allyCaster, allyTarget, allies, definition.effect(), definition.damageFormula(), currentTick);
                    continue;
                }
                applyEffectByText(ally, allies, allyTarget, definition.effect(), currentTick);
                broadcast(server, ally, definition.name(), Formatting.BLUE);
            }
        }
    }

    public boolean castSkillById(MinecraftServer server, LivingEntity caster, LivingEntity target, String skillId, long currentTick) {
        mob_skill_handler handler = skillHandlers.get(skillId);
        if (handler == null) {
            return false;
        }
        SkillDefinition definition = skillDefinitionsById.getOrDefault(
                skillId,
                new SkillDefinition(skillId, skillId, "主动", "命令触发", 0, "", ""));
        List<LivingEntity> allies = List.of(caster);
        List<LivingEntity> enemies = target == null ? collectNearbyEnemies(caster, 20.0D) : List.of(target);
        LivingEntity enemy = target != null && target.isAlive() ? target : findEnemy(caster, enemies);
        boolean success = handler.onActive(server, commonFunctions, caster, allies, enemy, definition.effect(), definition.damageFormula(), currentTick);
        if (!success) {
            success = handler.onStarUp(server, commonFunctions, caster, allies, enemies, definition.effect(), definition.damageFormula(), currentTick);
        }
        if (!success) {
            handler.onTick(server, commonFunctions, caster, allies, enemies, definition.effect(), definition.damageFormula(), currentTick);
            success = true;
        }
        if (success) {
            String skillName = definition.name() == null || definition.name().isBlank() ? skillId : definition.name();
            broadcast(server, caster, skillName, Formatting.AQUA);
        }
        return success;
    }

    public List<String> getAvailableSkillIds() {
        List<String> ids = new ArrayList<>(skillHandlers.keySet());
        ids.sort(String::compareTo);
        return ids;
    }

    public double getCritChanceBuffPercent(LivingEntity entity, long currentTick) {
        return commonFunctions.getCritChanceBuffPercent(entity.getUuid(), currentTick);
    }

    public double getCritDamageBuffPercent(LivingEntity entity, long currentTick) {
        return commonFunctions.getCritDamageBuffPercent(entity.getUuid(), currentTick);
    }

    public double getAttackSpeedBuffPercent(LivingEntity entity, long currentTick) {
        return commonFunctions.getAttackSpeedBuffPercent(entity.getUuid(), currentTick);
    }

    private void initializeUnits() {
        mobUnits.clear();
    }

    private void initializeSkillHandlers() {
        skillHandlers.clear();
        skillHandlers.put("gkgx", new gghl());
        skillHandlers.put("yflx", new ylqy());
        skillHandlers.put("cxbx", new cxbx());
        skillHandlers.put("czgn", new czgn());
        skillHandlers.put("hpzf", new hpzf());
        skillHandlers.put("bscz", new bscz());
        skillHandlers.put("ymhd", new ymhd());
        skillHandlers.put("jdrm", new jdrm());
        skillHandlers.put("chbs", new chbs());
        skillHandlers.put("nygl", new nygl());
        skillHandlers.put("jnnp", new jnnp());
        skillHandlers.put("frec", new frec());
        skillHandlers.put("sbdw", new sbdw());
        skillHandlers.put("csgz", new csgz());
        skillHandlers.put("jrqf", new jrqf());
        skillHandlers.put("wpds", new wpds());
        skillHandlers.put("yfgm", new yfgm());
        skillHandlers.put("fzfs", new fzfs());
        skillHandlers.put("gkzj", new gkzj());
        skillHandlers.put("lj", new lj());
        skillHandlers.put("lkzl", new lkzl());
        skillHandlers.put("smtj", new smtj());
        skillHandlers.put("gssz", new gssz());
        skillHandlers.put("sdxq", new sdxq());
        skillHandlers.put("wsxh", new wsxh());
        skillHandlers.put("lmjm", new lmjm());
        skillHandlers.put("zalw", new zalw());
        skillHandlers.put("jgdc", new jgdc());
        skillHandlers.put("xdwz", new xdwz());
        skillHandlers.put("jzps", new jzps());
        skillHandlers.put("ttcf", new ttcf());
        skillHandlers.put("fcdc", new fcdc());
        skillHandlers.put("rmhy", new rmhy());
        skillHandlers.put("csbs", new csbs());
        skillHandlers.put("kdtz", new kdtz());
        skillHandlers.put("tsyj", new tsyj());
        skillHandlers.put("zyhq", new zyhq());
        skillHandlers.put("piaofu", new piaofu());
        skillHandlers.put("hsxy", new hsxy());
        skillHandlers.put("mzdc", new mzdc());
        skillHandlers.put("bzgh", new bzgh());
        skillHandlers.put("jsmy", new jsmy());
        skillHandlers.put("sdmf", new sdmf());
        skillHandlers.put("jsph", new jsph());
        skillHandlers.put("pdsj", new pdsj());
        skillHandlers.put("ydzl", new ydzl());
        skillHandlers.put("xyj", new xyj());
        skillHandlers.put("ssbn", new ssbn());
        skillHandlers.put("jdxb", new jdxb());
        skillHandlers.put("pdsq", new pdsq());
        skillHandlers.put("ygfs", new ygfs());
        skillHandlers.put("rlcj", new rlcj());
        skillHandlers.put("ryxz", new ryxz());
        skillHandlers.put("gyjd", new gyjd());
        skillHandlers.put("whcz", new whcz());
        skillHandlers.put("sebj", new sebj());
        skillHandlers.put("sqhh", new sqhh());
        skillHandlers.put("ljxj", new ljxj());
        skillHandlers.put("gjqy", new gjqy());
        skillHandlers.put("sqsj", new sqsj());
        skillHandlers.put("skfy", new skfy());
        skillHandlers.put("sgys", new sgys());
        skillHandlers.put("czcf", new czcf());
        skillHandlers.put("jjyj", new jjyj());
        skillHandlers.put("tgjw", new tgjw());
        skillHandlers.put("czyx", new czyx());
        skillHandlers.put("ysys", new ysys());
        skillHandlers.put("xsyt", new xsyt());
        skillHandlers.put("jbhh", new jbhh());
        skillHandlers.put("bamboo_focus", new bamboo_focus());
        skillHandlers.put("lazy_counter", new lazy_counter());
        skillHandlers.put("yin_yang_guard", new yin_yang_guard());
        skillHandlers.put("spit_barrage", new spit_barrage());
        skillHandlers.put("pack_guard", new pack_guard());
        skillHandlers.put("caravan_cover", new caravan_cover());
        skillHandlers.put("guard_spit", new guard_spit());
        skillHandlers.put("trade_route_alarm", new trade_route_alarm());
        skillHandlers.put("caravan_bell", new caravan_bell());
        skillHandlers.put("venom_sting", new venom_sting());
        skillHandlers.put("swarm_fury", new swarm_fury());
        skillHandlers.put("queen_signal", new queen_signal());
        skillHandlers.put("crossbow_shot", new crossbow_shot());
        skillHandlers.put("gold_frenzy", new gold_frenzy());
        skillHandlers.put("loot_clamor", new loot_clamor());
        skillHandlers.put("gold_blade", new gold_blade());
        skillHandlers.put("rage_chain", new rage_chain());
        skillHandlers.put("undead_clamor", new undead_clamor());
        skillHandlers.put("frost_paw", new frost_paw());
        skillHandlers.put("ice_roar", new ice_roar());
        skillHandlers.put("glacier_guard", new glacier_guard());
        skillHandlers.put("venom_bite", new venom_bite());
        skillHandlers.put("wall_skitter", new wall_skitter());
        skillHandlers.put("venom_spread", new venom_spread());
        skillHandlers.put("web_snare", new web_snare());
        skillHandlers.put("pounce_strike", new pounce_strike());
        skillHandlers.put("web_hunt", new web_hunt());
        skillHandlers.put("ender_smash", new ender_smash());
        skillHandlers.put("void_shift", new void_shift());
        skillHandlers.put("void_pressure", new void_pressure());
        skillHandlers.put("throat_bite", new throat_bite());
        skillHandlers.put("pack_howl", new pack_howl());
        skillHandlers.put("hunt_howl", new hunt_howl());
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
        return mob_skill_utils.applyEffectText(commonFunctions, caster, allies, enemy, effectText, currentTick);
    }

    private void broadcast(MinecraftServer server, LivingEntity caster, String skillName, Formatting color) {
        String casterName = caster.getType().getName().getString();
        server.getPlayerManager().broadcast(Text.literal(casterName + " 释放了技能【" + skillName + "】").formatted(color), false);
    }

    private List<SkillDefinition> getSkills(LivingEntity entity) {
        Identifier id = Registries.ENTITY_TYPE.getId(entity.getType());
        return mobSkills.getOrDefault(id, List.of());
    }

    private LivingEntity findEnemy(LivingEntity caster, List<LivingEntity> enemies) {
        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity enemy : enemies) {
            if (!enemy.isAlive()) {
                continue;
            }
            if (xdwz.isUntargetableForStealth(enemy, caster.getEntityWorld().getTime())) {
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

    private List<LivingEntity> collectNearbyEnemies(LivingEntity caster, double range) {
        List<LivingEntity> result = new ArrayList<>();
        double rangeSquared = range * range;
        for (LivingEntity entity : caster.getEntityWorld().getEntitiesByClass(LivingEntity.class, caster.getBoundingBox().expand(range), living -> living != caster && living.isAlive())) {
            if (caster.squaredDistanceTo(entity) > rangeSquared) {
                continue;
            }
            if (xdwz.isUntargetableForStealth(entity, caster.getEntityWorld().getTime())) {
                continue;
            }
            result.add(entity);
        }
        return result;
    }

    private String cooldownKey(LivingEntity entity, String skillName) {
        return entity.getUuidAsString() + "|" + skillName;
    }

    private String skillKey(SkillDefinition definition) {
        if (definition.id() == null || definition.id().isBlank()) {
            return definition.name();
        }
        return definition.id();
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
                    getString(obj, "id", ""),
                    getString(obj, "name", "未知技能"),
                    getString(obj, "type", ""),
                    getString(obj, "triggerCondition", ""),
                    getInt(obj, "cooldown", 0),
                    getString(obj, "effect", ""),
                    getString(obj, "damageFormula", "")));
        }
        return defs;
    }

    private boolean shouldBroadcastBeforeDamage(SkillDefinition definition) {
        if (!definition.trigger().contains("常驻")) {
            return true;
        }
        return definition.effect().contains("概率");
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

    private record SkillDefinition(String id, String name, String type, String trigger, int cooldown, String effect, String damageFormula) {
    }
}
