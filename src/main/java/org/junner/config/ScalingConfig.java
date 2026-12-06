package org.junner.config;

import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlWriter;
import org.junner.JunnersBossAndMobScaling;
import org.junner.attachment.ScalingAttachments;
import org.junner.net.ConfigSnapshotPayload;
import org.junner.scaling.EntityClassifier;
import org.junner.tier.TierResolver;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Configuração do mod (NeoForge {@link ModConfigSpec}, formato TOML).
 * <p>
 * Usa {@link ModConfig.Type#COMMON} com nome explícito no diretório config do servidor. A edição in-game
 * acontece por {@link #applyUpdate(String, String)}, que muta e persiste a config via
 * {@link ModConfigSpec.ConfigValue#set(Object)} + {@link ModConfigSpec#save()}.
 */
public final class ScalingConfig {

    /** Tiers do Apotheosis, em ordem (mesmos nomes de {@code WorldTier#getSerializedName()}). */
    public static final String[] TIERS = { "haven", "frontier", "ascent", "summit", "pinnacle" };

    private static final double[] DEFAULT_HEALTH = { 1.0, 1.04, 1.08, 1.12, 1.16 };
    private static final double[] DEFAULT_DAMAGE = { 1.0, 1.05, 1.1, 1.15, 1.2 };
    private static final double[] DEFAULT_ARMOR = { 1.0, 1.05, 1.1, 1.15, 1.2 };
    private static final double[] DEFAULT_MINI_HEALTH = { 1.0, 1.1, 1.2, 1.4, 1.6 };
    private static final double[] DEFAULT_MINI_DAMAGE = { 1.0, 1.05, 1.1, 1.15, 1.25 };
    private static final double[] DEFAULT_MINI_ARMOR = { 1.0, 1.0, 1.0, 1.0, 1.0 };
    private static final double[] DEFAULT_BOSS_HEALTH = { 1.0, 1.2, 1.4, 1.7, 2.2 };
    private static final double[] DEFAULT_BOSS_DAMAGE = { 1.0, 1.1, 1.2, 1.35, 1.5 };
    private static final double[] DEFAULT_BOSS_ARMOR = { 1.0, 1.0, 1.0, 1.05, 1.1 };
    private static final double[] DEFAULT_WORLD_HEALTH = { 1.0, 1.3, 1.6, 2.0, 3.0 };
    private static final double[] DEFAULT_WORLD_DAMAGE = { 1.0, 1.15, 1.3, 1.5, 1.75 };
    private static final double[] DEFAULT_WORLD_ARMOR = { 1.0, 1.0, 1.05, 1.1, 1.15 };

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    private static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.BooleanValue SCALE_COMMON_MOBS;
    private static final ModConfigSpec.BooleanValue SCALE_BOSSES;
    private static final ModConfigSpec.BooleanValue SCALE_MAX_HEALTH;
    private static final ModConfigSpec.BooleanValue SCALE_ATTACK_DAMAGE;
    private static final ModConfigSpec.BooleanValue SCALE_ARMOR;
    private static final ModConfigSpec.BooleanValue DEBUG_LOG;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> EXCLUDED_ENTITIES;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> BOSS_ENTITIES;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> MINI_BOSS_ENTITIES;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> WORLD_BOSS_ENTITIES;
    private static final ModConfigSpec.BooleanValue PLAYER_SCALING_ENABLED;
    private static final ModConfigSpec.DoubleValue PLAYER_SCALING_RADIUS;
    private static final Map<String, ModConfigSpec.DoubleValue> PLAYER_HEALTH_EXPONENT = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> PLAYER_DAMAGE_EXPONENT = new HashMap<>();
    private static final ModConfigSpec.BooleanValue PLAYER_SCALING_DYNAMIC;
    private static final ModConfigSpec.DoubleValue BOSS_ARMOR_CAP;
    private static final ModConfigSpec.DoubleValue MOB_ARMOR_CAP;
    private static final ModConfigSpec.DoubleValue MOD_MULT_MINECRAFT;
    private static final ModConfigSpec.DoubleValue MOD_MULT_DEFAULT;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> MOD_MULT_OVERRIDES;

    private static final Map<String, ModConfigSpec.DoubleValue> MAX_HEALTH_MULT = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> ATTACK_DAMAGE_MULT = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> ARMOR_MULT = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> BOSS_MAX_HEALTH_MULT = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> BOSS_ATTACK_DAMAGE_MULT = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> BOSS_ARMOR_MULT = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> MINI_MAX_HEALTH_MULT = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> MINI_ATTACK_DAMAGE_MULT = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> MINI_ARMOR_MULT = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> WORLD_MAX_HEALTH_MULT = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> WORLD_ATTACK_DAMAGE_MULT = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> WORLD_ARMOR_MULT = new HashMap<>();

    static {
        BUILDER.push("general");
        ENABLED = BUILDER.comment("Interruptor geral do scaling.").define("enabled", true);
        SCALE_COMMON_MOBS = BUILDER.comment("Escala monstros comuns (hostis que não são boss).").define("scale_common_mobs", true);
        SCALE_BOSSES = BUILDER.comment("Escala bosses.").define("scale_bosses", true);
        SCALE_MAX_HEALTH = BUILDER.comment("Escala Max Health (modificador de atributo).").define("max_health", true);
        SCALE_ATTACK_DAMAGE = BUILDER.comment("Escala Attack Damage (multiplicador aplicado no evento de dano).").define("attack_damage", true);
        SCALE_ARMOR = BUILDER.comment("Escala Armor (multiplicador de atributo).").define("armor", true);
        DEBUG_LOG = BUILDER.comment("Logs detalhados de scaling (entidade, tier e multiplicadores).").define("debug_log", false);
        EXCLUDED_ENTITIES = BUILDER
            .comment("Entidades excluídas do scaling (ex.: \"minecraft:zombie\"). Formato \"modid:entidade\".")
            .defineListAllowEmpty("excluded_entities", List.of(), () -> "", o -> o instanceof String);
        BOSS_ENTITIES = BUILDER
            .comment("Entidades tratadas explicitamente como boss (ex.: \"iceandfire:fire_dragon\"). Formato \"modid:entidade\".")
            .defineListAllowEmpty("boss_entities", List.of(), () -> "", o -> o instanceof String);
        MINI_BOSS_ENTITIES = BUILDER
            .comment("Entidades classificadas como mini-boss. Esta lista prevalece sobre boss_entities.")
            .defineListAllowEmpty("mini_boss_entities", List.of(), () -> "", o -> o instanceof String);
        WORLD_BOSS_ENTITIES = BUILDER
            .comment("Entidades classificadas como world boss. Esta lista tem prioridade máxima.")
            .defineListAllowEmpty("world_boss_entities", List.of(), () -> "", o -> o instanceof String);
        BUILDER.pop();

        BUILDER.push("player_scaling");
        PLAYER_SCALING_ENABLED = BUILDER
            .comment("Escala vida/dano conforme o número de jogadores próximos.")
            .define("enabled", true);
        PLAYER_SCALING_RADIUS = BUILDER
            .comment("Raio (blocos) para contar jogadores próximos.")
            .defineInRange("radius", 100.0, 1.0, 512.0);
        String[] categories = { "mini_boss", "boss", "world_boss" };
        double[] healthExponents = { 0.10, 0.20, 0.30 };
        double[] damageExponents = { 0.0, 0.0, 0.05 };
        for (int i = 0; i < categories.length; i++) {
            String category = categories[i];
            PLAYER_HEALTH_EXPONENT.put(category, BUILDER
                .comment("Expoente de vida para " + category + " (jogadores próximos ^ expoente).")
                .defineInRange(category + "_health_exponent", healthExponents[i], 0.0, 4.0));
            PLAYER_DAMAGE_EXPONENT.put(category, BUILDER
                .comment("Expoente de dano para " + category + " (jogadores próximos ^ expoente).")
                .defineInRange(category + "_damage_exponent", damageExponents[i], 0.0, 4.0));
        }
        PLAYER_SCALING_DYNAMIC = BUILDER
            .comment("Reavalia dinamicamente conforme jogadores se aproximam/afastam.")
            .define("dynamic", true);
        BUILDER.pop();

        BUILDER.push("limits");
        BOSS_ARMOR_CAP = BUILDER
            .comment("Teto máximo da armadura produzida pelo nosso scaling para BOSSES (30 = 80% de redução de dano).")
            .defineInRange("boss_armor_cap", 30.0, 0.0, 100.0);
        MOB_ARMOR_CAP = BUILDER
            .comment("Teto máximo da armadura produzida pelo nosso scaling para MOBS COMUNS (armadura alta 'mura' armas de dano baixo).")
            .defineInRange("mob_armor_cap", 10.0, 0.0, 100.0);
        BUILDER.pop();

        BUILDER.push("mod_scaling");
        MOD_MULT_MINECRAFT = BUILDER
            .comment("Multiplicador extra para mobs vanilla (minecraft:*) aplicado sobre o multiplicador do tier.")
            .defineInRange("minecraft", 1.0, 0.0, 100.0);
        MOD_MULT_DEFAULT = BUILDER
            .comment("Multiplicador extra para mobs de outros mods (fallback) aplicado sobre o multiplicador do tier.")
            .defineInRange("default", 1.0, 0.0, 100.0);
        MOD_MULT_OVERRIDES = BUILDER
            .comment("Overrides por mod no formato \"modid:multiplicador\" (ex.: \"iceandfire:1.7\").")
            .defineListAllowEmpty("overrides", List.of(), () -> "", o -> o instanceof String);
        BUILDER.pop();

        BUILDER.push("multipliers");
        for (int i = 0; i < TIERS.length; i++) {
            String tier = TIERS[i];
            BUILDER.push(tier);
            MAX_HEALTH_MULT.put(tier, BUILDER
                .comment("Multiplicador de Max Health no tier " + tier + ".")
                .defineInRange("max_health", DEFAULT_HEALTH[i], 0.0, 1000.0));
            ATTACK_DAMAGE_MULT.put(tier, BUILDER
                .comment("Multiplicador de Attack Damage no tier " + tier + ".")
                .defineInRange("attack_damage", DEFAULT_DAMAGE[i], 0.0, 1000.0));
            ARMOR_MULT.put(tier, BUILDER
                .comment("Multiplicador de Armor no tier " + tier + ".")
                .defineInRange("armor", DEFAULT_ARMOR[i], 0.0, 1000.0));
            BUILDER.pop();
        }
        BUILDER.pop();

        BUILDER.push("boss_multipliers");
        for (int i = 0; i < TIERS.length; i++) {
            String tier = TIERS[i];
            BUILDER.push(tier);
            BOSS_MAX_HEALTH_MULT.put(tier, BUILDER
                .comment("Multiplicador de Max Health para BOSSES no tier " + tier + ".")
                .defineInRange("max_health", DEFAULT_BOSS_HEALTH[i], 0.0, 1000.0));
            BOSS_ATTACK_DAMAGE_MULT.put(tier, BUILDER
                .comment("Multiplicador de Attack Damage para BOSSES no tier " + tier + ".")
                .defineInRange("attack_damage", DEFAULT_BOSS_DAMAGE[i], 0.0, 1000.0));
            BOSS_ARMOR_MULT.put(tier, BUILDER
                .comment("Multiplicador de Armor para BOSSES no tier " + tier + ".")
                .defineInRange("armor", DEFAULT_BOSS_ARMOR[i], 0.0, 1000.0));
            BUILDER.pop();
        }
        BUILDER.pop();

        registerCategoryMultipliers("mini_boss_multipliers", MINI_MAX_HEALTH_MULT,
            MINI_ATTACK_DAMAGE_MULT, MINI_ARMOR_MULT,
            DEFAULT_MINI_HEALTH, DEFAULT_MINI_DAMAGE, DEFAULT_MINI_ARMOR);
        registerCategoryMultipliers("world_boss_multipliers", WORLD_MAX_HEALTH_MULT,
            WORLD_ATTACK_DAMAGE_MULT, WORLD_ARMOR_MULT,
            DEFAULT_WORLD_HEALTH, DEFAULT_WORLD_DAMAGE, DEFAULT_WORLD_ARMOR);

        SPEC = BUILDER.build();
    }

    private static void registerCategoryMultipliers(String section,
        Map<String, ModConfigSpec.DoubleValue> health, Map<String, ModConfigSpec.DoubleValue> damage,
        Map<String, ModConfigSpec.DoubleValue> armor, double[] healthDefaults,
        double[] damageDefaults, double[] armorDefaults) {
        BUILDER.push(section);
        for (int i = 0; i < TIERS.length; i++) {
            String tier = TIERS[i];
            BUILDER.push(tier);
            health.put(tier, BUILDER.defineInRange("max_health", healthDefaults[i], 0.0, 1000.0));
            damage.put(tier, BUILDER.defineInRange("attack_damage", damageDefaults[i], 0.0, 1000.0));
            armor.put(tier, BUILDER.defineInRange("armor", armorDefaults[i], 0.0, 1000.0));
            BUILDER.pop();
        }
        BUILDER.pop();
    }

    private ScalingConfig() {}

    public static void register(ModContainer container) {
        Path configDir = FMLPaths.CONFIGDIR.get();
        Path current = configDir.resolve(JunnersBossAndMobScaling.CONFIG_FILE_NAME);
        Path previous = configDir.resolve("apothboss_scaling-server.toml");
        if (Files.isRegularFile(previous) && !Files.exists(current)) {
            try {
                Files.copy(previous, current);
            } catch (IOException e) {
                JunnersBossAndMobScaling.LOGGER.warn("Could not migrate the previous config to {}", current, e);
            }
        }
        container.registerConfig(ModConfig.Type.COMMON, SPEC, JunnersBossAndMobScaling.CONFIG_FILE_NAME);
    }

    /** Update only an untouched set of old defaults when the config loads. */
    public static void migratePlayerScalingDefaults(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() != SPEC || event.getConfig().getType() != ModConfig.Type.COMMON) {
            return;
        }
        String[] categories = { "mini_boss", "boss", "world_boss" };
        double[] oldHealth = { 0.20, 0.40, 0.60 };
        double[] oldDamage = { 0.0, 0.10, 0.15 };
        double[] newHealth = { 0.10, 0.20, 0.30 };
        double[] newDamage = { 0.0, 0.0, 0.05 };
        for (int i = 0; i < categories.length; i++) {
            if (Double.compare(PLAYER_HEALTH_EXPONENT.get(categories[i]).get(), oldHealth[i]) != 0
                || Double.compare(PLAYER_DAMAGE_EXPONENT.get(categories[i]).get(), oldDamage[i]) != 0) {
                return;
            }
        }
        for (int i = 0; i < categories.length; i++) {
            PLAYER_HEALTH_EXPONENT.get(categories[i]).set(newHealth[i]);
            PLAYER_DAMAGE_EXPONENT.get(categories[i]).set(newDamage[i]);
        }
        SPEC.save();
    }

    /** Keep the generated config flat, including after in-game saves and external reloads. */
    public static void removeTomlIndentation(ModConfigEvent event) {
        ModConfig config = event.getConfig();
        if (config.getSpec() != SPEC || config.getType() != ModConfig.Type.COMMON
            || config.getLoadedConfig() == null) {
            return;
        }

        Path path = config.getFullPath();
        TomlWriter writer = new TomlWriter();
        writer.setIndent("");
        StringWriter formatted = new StringWriter();
        writer.write(config.getLoadedConfig().config(), formatted);
        try {
            if (!formatted.toString().equals(Files.readString(path))) {
                writer.write(config.getLoadedConfig().config(), path, WritingMode.REPLACE_ATOMIC);
            }
        } catch (IOException e) {
            JunnersBossAndMobScaling.LOGGER.warn("Could not remove indentation from {}", path, e);
        }
    }

    // ---- getters ----

    public static boolean isEnabled() {
        return ENABLED.get();
    }

    public static boolean scaleCommonMobs() {
        return SCALE_COMMON_MOBS.get();
    }

    public static boolean scaleBosses() {
        return SCALE_BOSSES.get();
    }

    public static boolean scaleMaxHealth() {
        return SCALE_MAX_HEALTH.get();
    }

    public static boolean scaleAttackDamage() {
        return SCALE_ATTACK_DAMAGE.get();
    }

    public static boolean scaleArmor() {
        return SCALE_ARMOR.get();
    }

    public static boolean debugLog() {
        return DEBUG_LOG.get();
    }

    public static List<String> excludedEntities() {
        return List.copyOf(EXCLUDED_ENTITIES.get());
    }

    public static List<String> bossEntities() {
        return List.copyOf(BOSS_ENTITIES.get());
    }

    public static List<String> miniBossEntities() {
        return List.copyOf(MINI_BOSS_ENTITIES.get());
    }

    public static List<String> worldBossEntities() {
        return List.copyOf(WORLD_BOSS_ENTITIES.get());
    }

    public static boolean playerScalingEnabled() {
        return PLAYER_SCALING_ENABLED.get();
    }

    public static double playerScalingRadius() {
        return PLAYER_SCALING_RADIUS.get();
    }

    public static double playerHealthExponent(String category) {
        ModConfigSpec.DoubleValue value = PLAYER_HEALTH_EXPONENT.get(category);
        return value == null ? 0.0 : value.get();
    }

    public static double playerDamageExponent(String category) {
        ModConfigSpec.DoubleValue value = PLAYER_DAMAGE_EXPONENT.get(category);
        return value == null ? 0.0 : value.get();
    }

    public static boolean playerScalingDynamic() {
        return PLAYER_SCALING_DYNAMIC.get();
    }

    public static double bossArmorCap() {
        return BOSS_ARMOR_CAP.get();
    }

    public static double mobArmorCap() {
        return MOB_ARMOR_CAP.get();
    }

    public static double modMultMinecraft() {
        return MOD_MULT_MINECRAFT.get();
    }

    public static double modMultDefault() {
        return MOD_MULT_DEFAULT.get();
    }

    public static List<String> modMultOverrides() {
        return List.copyOf(MOD_MULT_OVERRIDES.get());
    }

    /** Resolve o multiplicador do mod a partir do id da entidade (ex.: "minecraft:zombie"). */
    public static double modMultiplier(String entityId) {
        String namespace = entityId;
        int colon = entityId.indexOf(':');
        if (colon >= 0) {
            namespace = entityId.substring(0, colon);
        }
        for (String entry : MOD_MULT_OVERRIDES.get()) {
            int idx = entry.indexOf(':');
            if (idx > 0 && entry.substring(0, idx).equals(namespace)) {
                try {
                    return Double.parseDouble(entry.substring(idx + 1).trim());
                } catch (NumberFormatException ignored) {
                    // entrada inválida, ignora
                }
            }
        }
        return "minecraft".equals(namespace) ? MOD_MULT_MINECRAFT.get() : MOD_MULT_DEFAULT.get();
    }

    public static double maxHealthMultiplier(String tier) {
        ModConfigSpec.DoubleValue v = MAX_HEALTH_MULT.get(tier);
        return v == null ? 1.0 : v.get();
    }

    public static double attackDamageMultiplier(String tier) {
        ModConfigSpec.DoubleValue v = ATTACK_DAMAGE_MULT.get(tier);
        return v == null ? 1.0 : v.get();
    }

    public static double armorMultiplier(String tier) {
        ModConfigSpec.DoubleValue v = ARMOR_MULT.get(tier);
        return v == null ? 1.0 : v.get();
    }

    public static double bossMaxHealthMultiplier(String tier) {
        ModConfigSpec.DoubleValue v = BOSS_MAX_HEALTH_MULT.get(tier);
        return v == null ? 1.0 : v.get();
    }

    public static double bossAttackDamageMultiplier(String tier) {
        ModConfigSpec.DoubleValue v = BOSS_ATTACK_DAMAGE_MULT.get(tier);
        return v == null ? 1.0 : v.get();
    }

    public static double bossArmorMultiplier(String tier) {
        ModConfigSpec.DoubleValue v = BOSS_ARMOR_MULT.get(tier);
        return v == null ? 1.0 : v.get();
    }

    public static double miniBossMaxHealthMultiplier(String tier) {
        return multiplier(MINI_MAX_HEALTH_MULT, tier);
    }

    public static double miniBossAttackDamageMultiplier(String tier) {
        return multiplier(MINI_ATTACK_DAMAGE_MULT, tier);
    }

    public static double miniBossArmorMultiplier(String tier) {
        return multiplier(MINI_ARMOR_MULT, tier);
    }

    public static double worldBossMaxHealthMultiplier(String tier) {
        return multiplier(WORLD_MAX_HEALTH_MULT, tier);
    }

    public static double worldBossAttackDamageMultiplier(String tier) {
        return multiplier(WORLD_ATTACK_DAMAGE_MULT, tier);
    }

    public static double worldBossArmorMultiplier(String tier) {
        return multiplier(WORLD_ARMOR_MULT, tier);
    }

    private static double multiplier(Map<String, ModConfigSpec.DoubleValue> values, String tier) {
        ModConfigSpec.DoubleValue value = values.get(tier);
        return value == null ? 1.0 : value.get();
    }

    public static void debug(String msg, Object... args) {
        if (DEBUG_LOG.get()) {
            JunnersBossAndMobScaling.LOGGER.debug("[" + JunnersBossAndMobScaling.DISPLAY_NAME + "] " + msg, args);
        }
    }

    // ---- edição in-game + snapshot ----

    /**
     * Aplica uma atualização de config vinda do cliente. Valida e persiste. Retorna {@code true} se aplicou.
     */
    public static boolean applyUpdate(String field, String value) {
        try {
            switch (field) {
                case "enabled" -> ENABLED.set(Boolean.parseBoolean(value));
                case "scale_common_mobs" -> SCALE_COMMON_MOBS.set(Boolean.parseBoolean(value));
                case "scale_bosses" -> SCALE_BOSSES.set(Boolean.parseBoolean(value));
                case "scale_max_health" -> SCALE_MAX_HEALTH.set(Boolean.parseBoolean(value));
                case "scale_attack_damage" -> SCALE_ATTACK_DAMAGE.set(Boolean.parseBoolean(value));
                case "scale_armor" -> SCALE_ARMOR.set(Boolean.parseBoolean(value));
                case "debug_log" -> DEBUG_LOG.set(Boolean.parseBoolean(value));
                case "excluded_entities" -> EXCLUDED_ENTITIES.set(parseList(value));
                case "boss_entities" -> BOSS_ENTITIES.set(parseList(value));
                case "mini_boss_entities" -> MINI_BOSS_ENTITIES.set(parseList(value));
                case "world_boss_entities" -> WORLD_BOSS_ENTITIES.set(parseList(value));
                case "player_scaling.enabled" -> PLAYER_SCALING_ENABLED.set(Boolean.parseBoolean(value));
                case "player_scaling.radius" -> PLAYER_SCALING_RADIUS.set(clamp(Double.parseDouble(value), 1.0, 512.0));
                case "player_scaling.dynamic" -> PLAYER_SCALING_DYNAMIC.set(Boolean.parseBoolean(value));
                case "boss_armor_cap" -> BOSS_ARMOR_CAP.set(clamp(Double.parseDouble(value), 0.0, 100.0));
                case "mob_armor_cap" -> MOB_ARMOR_CAP.set(clamp(Double.parseDouble(value), 0.0, 100.0));
                case "mod_scaling.minecraft" -> MOD_MULT_MINECRAFT.set(clamp(Double.parseDouble(value), 0.0, 100.0));
                case "mod_scaling.default" -> MOD_MULT_DEFAULT.set(clamp(Double.parseDouble(value), 0.0, 100.0));
                case "mod_scaling.overrides" -> MOD_MULT_OVERRIDES.set(parseList(value));
                case "reset_tiers" -> {
                    for (int i = 0; i < TIERS.length; i++) {
                        String tier = TIERS[i];
                        MAX_HEALTH_MULT.get(tier).set(DEFAULT_HEALTH[i]);
                        ATTACK_DAMAGE_MULT.get(tier).set(DEFAULT_DAMAGE[i]);
                        ARMOR_MULT.get(tier).set(DEFAULT_ARMOR[i]);
                    }
                }
                case "reset_boss_tiers" -> {
                    for (int i = 0; i < TIERS.length; i++) {
                        String tier = TIERS[i];
                        BOSS_MAX_HEALTH_MULT.get(tier).set(DEFAULT_BOSS_HEALTH[i]);
                        BOSS_ATTACK_DAMAGE_MULT.get(tier).set(DEFAULT_BOSS_DAMAGE[i]);
                        BOSS_ARMOR_MULT.get(tier).set(DEFAULT_BOSS_ARMOR[i]);
                    }
                }
                case "reset_mini_boss_tiers" -> resetCategory(MINI_MAX_HEALTH_MULT,
                    MINI_ATTACK_DAMAGE_MULT, MINI_ARMOR_MULT,
                    DEFAULT_MINI_HEALTH, DEFAULT_MINI_DAMAGE, DEFAULT_MINI_ARMOR);
                case "reset_world_boss_tiers" -> resetCategory(WORLD_MAX_HEALTH_MULT,
                    WORLD_ATTACK_DAMAGE_MULT, WORLD_ARMOR_MULT,
                    DEFAULT_WORLD_HEALTH, DEFAULT_WORLD_DAMAGE, DEFAULT_WORLD_ARMOR);
                case "preset" -> {
                    Presets.Preset preset = Presets.byId(value);
                    if (preset == null) {
                        return false;
                    }
                    for (int i = 0; i < TIERS.length; i++) {
                        String tier = TIERS[i];
                        MAX_HEALTH_MULT.get(tier).set(preset.commonHealth()[i]);
                        ATTACK_DAMAGE_MULT.get(tier).set(preset.commonDamage()[i]);
                        ARMOR_MULT.get(tier).set(preset.commonArmor()[i]);
                        BOSS_MAX_HEALTH_MULT.get(tier).set(preset.bossHealth()[i]);
                        BOSS_ATTACK_DAMAGE_MULT.get(tier).set(preset.bossDamage()[i]);
                        BOSS_ARMOR_MULT.get(tier).set(preset.bossArmor()[i]);
                    }
                }
                default -> {
                    if (field.startsWith("player_scaling.")) {
                        String key = field.substring("player_scaling.".length());
                        Map<String, ModConfigSpec.DoubleValue> values = key.endsWith("_health_exponent")
                            ? PLAYER_HEALTH_EXPONENT : PLAYER_DAMAGE_EXPONENT;
                        String suffix = key.endsWith("_health_exponent") ? "_health_exponent" : "_damage_exponent";
                        if (!key.endsWith(suffix)) {
                            return false;
                        }
                        ModConfigSpec.DoubleValue v = values.get(key.substring(0, key.length() - suffix.length()));
                        if (v == null) {
                            return false;
                        }
                        v.set(clamp(Double.parseDouble(value), 0.0, 4.0));
                    } else if (field.startsWith("mini_boss_")) {
                        if (!updateCategoryMultiplier(field.substring("mini_boss_".length()), value,
                            MINI_MAX_HEALTH_MULT, MINI_ATTACK_DAMAGE_MULT, MINI_ARMOR_MULT)) {
                            return false;
                        }
                    } else if (field.startsWith("world_boss_")) {
                        if (!updateCategoryMultiplier(field.substring("world_boss_".length()), value,
                            WORLD_MAX_HEALTH_MULT, WORLD_ATTACK_DAMAGE_MULT, WORLD_ARMOR_MULT)) {
                            return false;
                        }
                    } else if (field.startsWith("max_health.")) {
                        String tier = field.substring("max_health.".length());
                        ModConfigSpec.DoubleValue v = MAX_HEALTH_MULT.get(tier);
                        if (v == null) {
                            return false;
                        }
                        v.set(clamp(Double.parseDouble(value), 0.0, 1000.0));
                    } else if (field.startsWith("attack_damage.")) {
                        String tier = field.substring("attack_damage.".length());
                        ModConfigSpec.DoubleValue v = ATTACK_DAMAGE_MULT.get(tier);
                        if (v == null) {
                            return false;
                        }
                        v.set(clamp(Double.parseDouble(value), 0.0, 1000.0));
                    } else if (field.startsWith("armor.")) {
                        String tier = field.substring("armor.".length());
                        ModConfigSpec.DoubleValue v = ARMOR_MULT.get(tier);
                        if (v == null) {
                            return false;
                        }
                        v.set(clamp(Double.parseDouble(value), 0.0, 1000.0));
                    } else if (field.startsWith("boss_max_health.")) {
                        String tier = field.substring("boss_max_health.".length());
                        ModConfigSpec.DoubleValue v = BOSS_MAX_HEALTH_MULT.get(tier);
                        if (v == null) {
                            return false;
                        }
                        v.set(clamp(Double.parseDouble(value), 0.0, 1000.0));
                    } else if (field.startsWith("boss_attack_damage.")) {
                        String tier = field.substring("boss_attack_damage.".length());
                        ModConfigSpec.DoubleValue v = BOSS_ATTACK_DAMAGE_MULT.get(tier);
                        if (v == null) {
                            return false;
                        }
                        v.set(clamp(Double.parseDouble(value), 0.0, 1000.0));
                    } else if (field.startsWith("boss_armor.")) {
                        String tier = field.substring("boss_armor.".length());
                        ModConfigSpec.DoubleValue v = BOSS_ARMOR_MULT.get(tier);
                        if (v == null) {
                            return false;
                        }
                        v.set(clamp(Double.parseDouble(value), 0.0, 1000.0));
                    } else {
                        return false;
                    }
                }
            }
            SPEC.save();
            return true;
        }
        catch (Exception e) {
            JunnersBossAndMobScaling.LOGGER.warn("Could not apply config update ({} = {}): {}", field, value, e.getMessage());
            return false;
        }
    }

    private static void resetCategory(Map<String, ModConfigSpec.DoubleValue> health,
        Map<String, ModConfigSpec.DoubleValue> damage, Map<String, ModConfigSpec.DoubleValue> armor,
        double[] healthDefaults, double[] damageDefaults, double[] armorDefaults) {
        for (int i = 0; i < TIERS.length; i++) {
            String tier = TIERS[i];
            health.get(tier).set(healthDefaults[i]);
            damage.get(tier).set(damageDefaults[i]);
            armor.get(tier).set(armorDefaults[i]);
        }
    }

    private static boolean updateCategoryMultiplier(String field, String value,
        Map<String, ModConfigSpec.DoubleValue> health,
        Map<String, ModConfigSpec.DoubleValue> damage,
        Map<String, ModConfigSpec.DoubleValue> armor) {
        String[] parts = field.split("\\.", 2);
        if (parts.length != 2) {
            return false;
        }
        Map<String, ModConfigSpec.DoubleValue> values = switch (parts[0]) {
            case "max_health" -> health;
            case "attack_damage" -> damage;
            case "armor" -> armor;
            default -> null;
        };
        if (values == null || !values.containsKey(parts[1])) {
            return false;
        }
        values.get(parts[1]).set(clamp(Double.parseDouble(value), 0.0, 1000.0));
        return true;
    }

    /** Constrói o snapshot enviado ao cliente (config + tier do jogador + entidades escaladas próximas). */
    public static ConfigSnapshotPayload buildSnapshot(ServerPlayer player) {
        String tier = TierResolver.tierName(player);
        return new ConfigSnapshotPayload(
            isEnabled(), scaleCommonMobs(), scaleBosses(), scaleMaxHealth(), scaleAttackDamage(), scaleArmor(), debugLog(),
            bossArmorCap(), mobArmorCap(),
            playerScalingEnabled(), playerScalingRadius(), playerScalingDynamic(),
            playerHealthExponent("mini_boss"), playerDamageExponent("mini_boss"),
            playerHealthExponent("boss"), playerDamageExponent("boss"),
            playerHealthExponent("world_boss"), playerDamageExponent("world_boss"),
            modMultMinecraft(), modMultDefault(), String.join(",", modMultOverrides()),
            String.join(",", excludedEntities()),
            String.join(",", bossEntities()),
            String.join(",", miniBossEntities()), String.join(",", worldBossEntities()),
            maxHealthMultiplierList(), attackDamageMultiplierList(), armorMultiplierList(),
            bossMaxHealthMultiplierList(), bossAttackDamageMultiplierList(), bossArmorMultiplierList(),
            categoryMultiplierList(MINI_MAX_HEALTH_MULT), categoryMultiplierList(MINI_ATTACK_DAMAGE_MULT),
            categoryMultiplierList(MINI_ARMOR_MULT), categoryMultiplierList(WORLD_MAX_HEALTH_MULT),
            categoryMultiplierList(WORLD_ATTACK_DAMAGE_MULT), categoryMultiplierList(WORLD_ARMOR_MULT),
            tier,
            nearbyScaled(player),
            modNamespaces());
    }

    private static List<Double> maxHealthMultiplierList() {
        List<Double> list = new ArrayList<>(TIERS.length);
        for (String t : TIERS) {
            list.add(maxHealthMultiplier(t));
        }
        return list;
    }

    private static List<Double> attackDamageMultiplierList() {
        List<Double> list = new ArrayList<>(TIERS.length);
        for (String t : TIERS) {
            list.add(attackDamageMultiplier(t));
        }
        return list;
    }

    private static List<Double> armorMultiplierList() {
        List<Double> list = new ArrayList<>(TIERS.length);
        for (String t : TIERS) {
            list.add(armorMultiplier(t));
        }
        return list;
    }

    private static List<Double> bossMaxHealthMultiplierList() {
        List<Double> list = new ArrayList<>(TIERS.length);
        for (String t : TIERS) {
            list.add(bossMaxHealthMultiplier(t));
        }
        return list;
    }

    private static List<Double> bossAttackDamageMultiplierList() {
        List<Double> list = new ArrayList<>(TIERS.length);
        for (String t : TIERS) {
            list.add(bossAttackDamageMultiplier(t));
        }
        return list;
    }

    private static List<Double> bossArmorMultiplierList() {
        List<Double> list = new ArrayList<>(TIERS.length);
        for (String t : TIERS) {
            list.add(bossArmorMultiplier(t));
        }
        return list;
    }

    private static List<Double> categoryMultiplierList(Map<String, ModConfigSpec.DoubleValue> values) {
        List<Double> list = new ArrayList<>(TIERS.length);
        for (String tier : TIERS) {
            list.add(multiplier(values, tier));
        }
        return list;
    }

    private static List<ConfigSnapshotPayload.EntityInfo> nearbyScaled(ServerPlayer player) {
        List<ConfigSnapshotPayload.EntityInfo> list = new ArrayList<>();
        AABB box = player.getBoundingBox().inflate(64.0);
        for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, box, m -> !m.getData(ScalingAttachments.SCALED_TIER.get()).isEmpty())) {
            String tier = mob.getData(ScalingAttachments.SCALED_TIER.get());
            EntityClassifier.Category category = EntityClassifier.category(mob);
            double health = switch (category) {
                case COMMON -> maxHealthMultiplier(tier);
                case MINI_BOSS -> miniBossMaxHealthMultiplier(tier);
                case BOSS -> bossMaxHealthMultiplier(tier);
                case WORLD_BOSS -> worldBossMaxHealthMultiplier(tier);
            };
            double damage = switch (category) {
                case COMMON -> attackDamageMultiplier(tier);
                case MINI_BOSS -> miniBossAttackDamageMultiplier(tier);
                case BOSS -> bossAttackDamageMultiplier(tier);
                case WORLD_BOSS -> worldBossAttackDamageMultiplier(tier);
            };
            list.add(new ConfigSnapshotPayload.EntityInfo(
                EntityClassifier.entityId(mob), tier, health, damage));
            if (list.size() >= 64) {
                break;
            }
        }
        return list;
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static List<String> parseList(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    /** Namespaces (mods) que registram entidades, em ordem alfabética (exceto "minecraft"). */
    private static List<String> modNamespaces() {
        TreeSet<String> namespaces = new TreeSet<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            var key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (key != null && !"minecraft".equals(key.getNamespace())) {
                namespaces.add(key.getNamespace());
            }
        }
        return new ArrayList<>(namespaces);
    }
}
