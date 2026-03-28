package com.lemondev.minecraftdouququ.module.combat.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lemondev.minecraftdouququ.MinecraftDouququMod;
import com.lemondev.minecraftdouququ.module.combat.attribute.AttackPower;
import com.lemondev.minecraftdouququ.module.combat.attribute.DefensePower;
import com.lemondev.minecraftdouququ.module.combat.attribute.EquipmentAttributeNeutralizer;
import com.lemondev.minecraftdouququ.module.combat.attribute.HealthPoint;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

public final class MobGrowthConfigService {
    private static final MobGrowthConfigService INSTANCE = new MobGrowthConfigService();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String ADMIN_FILE_NAME = "minecraftdouququ-admin-growth.json";
    private final Map<Identifier, MobGrowthProfile> profiles = new HashMap<>();
    private AdminConfig adminConfig = AdminConfig.defaultConfig();

    private MobGrowthConfigService() {
    }

    public static MobGrowthConfigService get() {
        return INSTANCE;
    }

    public LoadReport initialize() {
        return reload();
    }

    public LoadReport reload() {
        profiles.clear();
        int loaded = loadDefaultProfiles();
        adminConfig = loadAdminConfig();
        return new LoadReport(loaded, adminConfig.mobOverrides().size(), adminConfig.enabled());
    }

    public int profileCount() {
        return profiles.size();
    }

    public int clampStar(LivingEntity entity, int requestedStar) {
        Identifier id = Registries.ENTITY_TYPE.getId(entity.getType());
        MobGrowthProfile profile = profiles.get(id);
        if (profile == null) {
            return Math.max(1, requestedStar);
        }
        int maxStar = profile.progression().maxStar();
        MobOverride override = activeOverride(id);
        if (override != null && override.maxStar() != null) {
            maxStar = Math.min(maxStar, Math.max(1, override.maxStar()));
        }
        return Math.max(1, Math.min(requestedStar, maxStar));
    }

    public int killRequiredPerStar(LivingEntity entity) {
        Identifier id = Registries.ENTITY_TYPE.getId(entity.getType());
        MobGrowthProfile profile = profiles.get(id);
        if (profile == null) {
            return 1;
        }
        return Math.max(1, profile.progression().killRequiredPerStar());
    }

    public double resolveAttackFallback(LivingEntity entity, int star) {
        Identifier id = Registries.ENTITY_TYPE.getId(entity.getType());
        MobGrowthProfile profile = profiles.get(id);
        if (profile == null) {
            return 1.0D;
        }
        int clampedStar = clampStar(entity, star);
        EffectiveStats stats = resolveEffectiveStats(id, profile, clampedStar);
        return Math.max(1.0D, stats.attack());
    }

    public void applyGrowthStats(LivingEntity entity, int star) {
        Identifier id = Registries.ENTITY_TYPE.getId(entity.getType());
        MobGrowthProfile profile = profiles.get(id);
        if (profile == null) {
            return;
        }
        int clampedStar = clampStar(entity, star);
        EffectiveStats stats = resolveEffectiveStats(id, profile, clampedStar);
        double oldMax = entity.getMaxHealth();
        double oldHealth = entity.getHealth();
        HealthPoint.setBase(entity, stats.health());
        AttackPower.setBase(entity, stats.attack());
        DefensePower.setBase(entity, stats.defense());
        var moveSpeedAttr = entity.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (moveSpeedAttr != null) {
            moveSpeedAttr.setBaseValue(stats.moveSpeed());
        }
        EquipmentAttributeNeutralizer.refresh(entity);
        HealthPoint.keepRatioAfterMaxChange(entity, oldMax, oldHealth);
    }

    public double computeCombatPower(LivingEntity entity, int star) {
        Identifier id = Registries.ENTITY_TYPE.getId(entity.getType());
        MobGrowthProfile profile = profiles.get(id);
        if (profile == null) {
            double health = entity.getMaxHealth();
            double attack = Math.max(1.0D, AttackPower.read(entity, 1.0D));
            GlobalConfig global = activeGlobal();
            return health * global.powerHealthWeight()
                    + attack * global.powerAttackWeight()
                    + global.powerSkillWeight()
                    + star * global.powerStarWeight();
        }
        int clampedStar = clampStar(entity, star);
        EffectiveStats stats = resolveEffectiveStats(id, profile, clampedStar);
        GlobalConfig global = activeGlobal();
        return stats.health() * global.powerHealthWeight()
                + stats.attack() * global.powerAttackWeight()
                + stats.skillPowerMultiplier() * global.powerSkillWeight()
                + clampedStar * global.powerStarWeight();
    }

    private EffectiveStats resolveEffectiveStats(Identifier mobId, MobGrowthProfile profile, int star) {
        MobOverride override = activeOverride(mobId);
        StarValue explicit = profile.progression().starValues().get(star);
        if (explicit != null) {
            if (star == 1) {
                return new EffectiveStats(
                        profile.baseStats().health(),
                        profile.baseStats().attack(),
                        profile.baseStats().defense(),
                        profile.baseStats().moveSpeed(),
                        explicit.skillPowerMultiplier());
            }
            return new EffectiveStats(
                    explicit.health(),
                    explicit.attack(),
                    explicit.defense(),
                    explicit.moveSpeed(),
                    explicit.skillPowerMultiplier());
        }
        Growth growth = profile.progression().growth();
        GlobalConfig global = activeGlobal();
        double healthScale = growth.healthPerStar() * (override != null && override.healthGrowthScale() != null ? override.healthGrowthScale() : global.healthGrowthScale());
        double attackScale = growth.attackPerStar() * (override != null && override.attackGrowthScale() != null ? override.attackGrowthScale() : global.attackGrowthScale());
        double skillScale = growth.skillPowerPerStar() * (override != null && override.skillGrowthScale() != null ? override.skillGrowthScale() : global.skillGrowthScale());
        int levelOffset = Math.max(0, star - 1);
        double health = profile.baseStats().health() * (1.0D + healthScale * levelOffset);
        double attack = profile.baseStats().attack() * (1.0D + attackScale * levelOffset);
        double skill = 1.0D + skillScale * levelOffset;
        return new EffectiveStats(health, attack, profile.baseStats().defense(), profile.baseStats().moveSpeed(), skill);
    }

    private MobOverride activeOverride(Identifier mobId) {
        if (!adminConfig.enabled()) {
            return null;
        }
        return adminConfig.mobOverrides().get(mobId.toString());
    }

    private GlobalConfig activeGlobal() {
        if (!adminConfig.enabled()) {
            return GlobalConfig.defaults();
        }
        return adminConfig.global();
    }

    private int loadDefaultProfiles() {
        Optional<Path> root = FabricLoader.getInstance()
                .getModContainer(MinecraftDouququMod.MOD_ID)
                .flatMap(container -> container.findPath("assets/" + MinecraftDouququMod.MOD_ID + "/data/mobs"));
        if (root.isEmpty()) {
            MinecraftDouququMod.LOGGER.warn("未找到生物数值目录: assets/{}/data/mobs", MinecraftDouququMod.MOD_ID);
            return 0;
        }
        int count = 0;
        try (Stream<Path> files = Files.walk(root.get())) {
            for (Path path : (Iterable<Path>) files.filter(file -> file.toString().endsWith(".json"))::iterator) {
                try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                    JsonObject rootObj = JsonParser.parseReader(reader).getAsJsonObject();
                    MobGrowthProfile profile = parseProfile(rootObj);
                    if (profile != null) {
                        profiles.put(profile.mobId(), profile);
                        count++;
                    }
                } catch (Exception e) {
                    MinecraftDouququMod.LOGGER.warn("读取生物配置失败: {}", path, e);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("遍历生物配置目录失败", e);
        }
        return count;
    }

    private AdminConfig loadAdminConfig() {
        Path configDir = FabricLoader.getInstance().getConfigDir();
        Path adminFile = configDir.resolve(ADMIN_FILE_NAME);
        try {
            Files.createDirectories(configDir);
            if (!Files.exists(adminFile)) {
                AdminConfig defaultConfig = AdminConfig.defaultConfig();
                try (Writer writer = Files.newBufferedWriter(adminFile, StandardCharsets.UTF_8)) {
                    GSON.toJson(defaultConfig.toJson(), writer);
                }
                return defaultConfig;
            }
            try (Reader reader = Files.newBufferedReader(adminFile, StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                return AdminConfig.fromJson(json);
            }
        } catch (Exception e) {
            throw new IllegalStateException("加载管理员成长配置失败: " + adminFile, e);
        }
    }

    private MobGrowthProfile parseProfile(JsonObject rootObj) {
        String idText = getString(rootObj, "id", "");
        Identifier mobId = normalizeMobId(idText);
        if (mobId == null) {
            return null;
        }
        JsonObject baseStatsObj = rootObj.getAsJsonObject("baseStats");
        JsonObject progressionObj = rootObj.getAsJsonObject("starProgression");
        if (baseStatsObj == null || progressionObj == null) {
            return null;
        }
        BaseStats baseStats = new BaseStats(
                getDouble(baseStatsObj, "health", 20.0D),
                getDouble(baseStatsObj, "attack", 2.0D),
                getDouble(baseStatsObj, "defense", 0.0D),
                getDouble(baseStatsObj, "moveSpeed", 0.25D));
        int maxStar = Math.max(1, getInt(progressionObj, "maxStar", 3));
        int killRequired = Math.max(1, getInt(progressionObj, "killRequiredPerStar", 1));
        JsonObject growthObj = progressionObj.getAsJsonObject("growth");
        Growth growth = new Growth(
                getDouble(growthObj, "healthPerStar", 0.16D),
                getDouble(growthObj, "attackPerStar", 0.16D),
                getDouble(growthObj, "skillPowerPerStar", 0.12D));
        Map<Integer, StarValue> starValues = new HashMap<>();
        JsonArray values = progressionObj.getAsJsonArray("starValues");
        if (values != null) {
            for (JsonElement element : values) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject valueObj = element.getAsJsonObject();
                int star = Math.max(1, getInt(valueObj, "star", 1));
                starValues.put(star, new StarValue(
                        star,
                        getDouble(valueObj, "health", baseStats.health()),
                        getDouble(valueObj, "attack", baseStats.attack()),
                        getDouble(valueObj, "defense", baseStats.defense()),
                        getDouble(valueObj, "moveSpeed", baseStats.moveSpeed()),
                        getDouble(valueObj, "skillPowerMultiplier", 1.0D)));
            }
        }
        return new MobGrowthProfile(mobId, baseStats, new StarProgression(maxStar, killRequired, growth, starValues));
    }

    private Identifier normalizeMobId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        Identifier parsed = Identifier.tryParse(raw);
        if (parsed == null) {
            return null;
        }
        String namespace = parsed.getNamespace();
        String path = parsed.getPath();
        if ("mob".equals(namespace)) {
            return Identifier.of("minecraft", path);
        }
        if ("minecraft".equals(namespace) && path.startsWith("mob_") && path.length() > 4) {
            return Identifier.of("minecraft", path.substring(4));
        }
        if ("mob".equals(path) || "mob_".equals(path)) {
            return null;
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

    private static double getDouble(JsonObject obj, String key, double fallback) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) {
            return fallback;
        }
        return obj.get(key).getAsDouble();
    }

    public record LoadReport(int loadedProfiles, int adminOverrides, boolean adminConfigEnabled) {
    }

    private record MobGrowthProfile(Identifier mobId, BaseStats baseStats, StarProgression progression) {
    }

    private record BaseStats(double health, double attack, double defense, double moveSpeed) {
    }

    private record StarProgression(int maxStar, int killRequiredPerStar, Growth growth, Map<Integer, StarValue> starValues) {
    }

    private record Growth(double healthPerStar, double attackPerStar, double skillPowerPerStar) {
    }

    private record StarValue(int star, double health, double attack, double defense, double moveSpeed, double skillPowerMultiplier) {
    }

    private record EffectiveStats(double health, double attack, double defense, double moveSpeed, double skillPowerMultiplier) {
    }

    private record MobOverride(Double healthGrowthScale, Double attackGrowthScale, Double skillGrowthScale, Integer maxStar) {
    }

    private record GlobalConfig(
            double healthGrowthScale,
            double attackGrowthScale,
            double skillGrowthScale,
            double powerHealthWeight,
            double powerAttackWeight,
            double powerSkillWeight,
            double powerStarWeight
    ) {
        private static GlobalConfig defaults() {
            return new GlobalConfig(1.0D, 1.0D, 1.0D, 0.45D, 6.0D, 120.0D, 35.0D);
        }

        private JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("healthGrowthScale", healthGrowthScale);
            obj.addProperty("attackGrowthScale", attackGrowthScale);
            obj.addProperty("skillGrowthScale", skillGrowthScale);
            obj.addProperty("powerHealthWeight", powerHealthWeight);
            obj.addProperty("powerAttackWeight", powerAttackWeight);
            obj.addProperty("powerSkillWeight", powerSkillWeight);
            obj.addProperty("powerStarWeight", powerStarWeight);
            return obj;
        }

        private static GlobalConfig fromJson(JsonObject obj) {
            GlobalConfig defaults = defaults();
            if (obj == null) {
                return defaults;
            }
            return new GlobalConfig(
                    getDouble(obj, "healthGrowthScale", defaults.healthGrowthScale),
                    getDouble(obj, "attackGrowthScale", defaults.attackGrowthScale),
                    getDouble(obj, "skillGrowthScale", defaults.skillGrowthScale),
                    getDouble(obj, "powerHealthWeight", defaults.powerHealthWeight),
                    getDouble(obj, "powerAttackWeight", defaults.powerAttackWeight),
                    getDouble(obj, "powerSkillWeight", defaults.powerSkillWeight),
                    getDouble(obj, "powerStarWeight", defaults.powerStarWeight));
        }
    }

    private record AdminConfig(boolean enabled, GlobalConfig global, Map<String, MobOverride> mobOverrides) {
        private static AdminConfig defaultConfig() {
            return new AdminConfig(true, GlobalConfig.defaults(), new HashMap<>());
        }

        private JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("enabled", enabled);
            obj.add("global", global.toJson());
            JsonObject overrides = new JsonObject();
            for (Map.Entry<String, MobOverride> entry : mobOverrides.entrySet()) {
                JsonObject value = new JsonObject();
                MobOverride override = entry.getValue();
                if (override.healthGrowthScale() != null) {
                    value.addProperty("healthGrowthScale", override.healthGrowthScale());
                }
                if (override.attackGrowthScale() != null) {
                    value.addProperty("attackGrowthScale", override.attackGrowthScale());
                }
                if (override.skillGrowthScale() != null) {
                    value.addProperty("skillGrowthScale", override.skillGrowthScale());
                }
                if (override.maxStar() != null) {
                    value.addProperty("maxStar", override.maxStar());
                }
                overrides.add(entry.getKey(), value);
            }
            obj.add("mobOverrides", overrides);
            return obj;
        }

        private static AdminConfig fromJson(JsonObject obj) {
            if (obj == null) {
                return defaultConfig();
            }
            boolean enabled = !obj.has("enabled") || obj.get("enabled").getAsBoolean();
            GlobalConfig global = GlobalConfig.fromJson(obj.getAsJsonObject("global"));
            Map<String, MobOverride> overrides = new HashMap<>();
            JsonObject mobOverridesObj = obj.getAsJsonObject("mobOverrides");
            if (mobOverridesObj != null) {
                for (Map.Entry<String, JsonElement> entry : mobOverridesObj.entrySet()) {
                    if (!entry.getValue().isJsonObject()) {
                        continue;
                    }
                    JsonObject value = entry.getValue().getAsJsonObject();
                    overrides.put(entry.getKey(), new MobOverride(
                            value.has("healthGrowthScale") ? value.get("healthGrowthScale").getAsDouble() : null,
                            value.has("attackGrowthScale") ? value.get("attackGrowthScale").getAsDouble() : null,
                            value.has("skillGrowthScale") ? value.get("skillGrowthScale").getAsDouble() : null,
                            value.has("maxStar") ? value.get("maxStar").getAsInt() : null));
                }
            }
            return new AdminConfig(enabled, global, overrides);
        }
    }
}
