package dev.apothbossscaling.scaling;

import dev.apothbossscaling.attachment.ScalingAttachments;
import dev.apothbossscaling.config.ScalingConfig;
import dev.apothbossscaling.scaling.EntityClassifier.Category;
import dev.apothbossscaling.tier.TierResolver;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * Orquestra o scaling: resolve o tier, classifica a entidade e aplica os multiplicadores.
 * <p>
 * Vida e dano usam expoentes de jogadores separados por categoria; armadura usa apenas tier e mod.
 * A reavaliação dinâmica ajusta conforme jogadores se aproximam/afastam.
 */
public final class ScalingEngine {

    private ScalingEngine() {}

    /**
     * Chamado no spawn e no join da entidade.
     */
    public static void onEntityJoinOrSpawn(ServerLevel level, Mob mob) {
        if (!ScalingConfig.isEnabled()) {
            return;
        }
        if (mob.level().isClientSide()) {
            return;
        }

        String stored = mob.getData(ScalingAttachments.SCALED_TIER.get());
        if (!stored.isEmpty()) {
            if (!EntityClassifier.shouldScale(mob)) {
                clearScaling(mob);
                return;
            }
            reapply(mob, stored);
            return;
        }

        Player nearest = TierResolver.nearestPlayer(level, mob);
        if (nearest == null) {
            return; // sem contexto de jogador, não escala
        }
        apply(mob, TierResolver.tierName(nearest));
    }

    private static void apply(Mob mob, String tierName) {
        if (!EntityClassifier.shouldScale(mob)) {
            return;
        }

        // Classifica pelo boss bar ou listas manuais e guarda a compatibilidade com saves antigos.
        Category category = EntityClassifier.category(mob);
        mob.setData(ScalingAttachments.IS_BOSS.get(), category != Category.COMMON);

        double modMult = modMultiplier(mob);
        int players = nearbyPlayers(mob, category);
        double healthMult = tierHealth(tierName, category) * playerMultiplier(players, healthExponent(category)) * modMult;
        double damageMult = tierDamage(tierName, category) * playerMultiplier(players, damageExponent(category)) * modMult;
        double armorMult = tierArmor(tierName, category) * modMult;

        float healthPct = mob.getHealth() / mob.getMaxHealth();
        if (ScalingConfig.scaleMaxHealth()) {
            AttributeScaler.applyMaxHealth(mob, healthMult);
        }
        if (ScalingConfig.scaleArmor()) {
            AttributeScaler.applyArmor(mob, armorMult, armorCap(category));
        }
        mob.setData(ScalingAttachments.SCALED_TIER.get(), tierName);
        mob.setData(ScalingAttachments.DAMAGE_MULTIPLIER.get(), (float) damageMult);
        mob.setHealth(healthPct * mob.getMaxHealth());

        ScalingConfig.debug("Escalado {} para tier {} (vida x{}, dano x{})", mob.getName().getString(), tierName, healthMult, damageMult);
    }

    private static void reapply(Mob mob, String tierName) {
        Category category = EntityClassifier.category(mob);
        mob.setData(ScalingAttachments.IS_BOSS.get(), category != Category.COMMON);
        double modMult = modMultiplier(mob);
        int players = nearbyPlayers(mob, category);
        double healthMult = tierHealth(tierName, category) * playerMultiplier(players, healthExponent(category)) * modMult;
        double damageMult = tierDamage(tierName, category) * playerMultiplier(players, damageExponent(category)) * modMult;
        double armorMult = tierArmor(tierName, category) * modMult;

        float healthPct = mob.getHealth() / mob.getMaxHealth();
        if (ScalingConfig.scaleMaxHealth()) {
            AttributeScaler.applyMaxHealth(mob, healthMult);
        }
        if (ScalingConfig.scaleArmor()) {
            AttributeScaler.applyArmor(mob, armorMult, armorCap(category));
        }
        mob.setData(ScalingAttachments.DAMAGE_MULTIPLIER.get(), (float) damageMult);
        mob.setHealth(healthPct * mob.getMaxHealth());
    }

    /**
     * Reavalia o scaling de uma entidade já escalada. Reaplica os modificadores de forma idempotente
     * (auto-cura: se uma fase/transformação remover atributos, eles voltam), e preserva a fração de vida
     * quando o multiplicador por jogadores muda.
     */
    public static void recomputePlayerScaling(Mob mob) {
        String tier = mob.getData(ScalingAttachments.SCALED_TIER.get());
        if (tier.isEmpty()) {
            return;
        }
        if (!EntityClassifier.shouldScale(mob)) {
            clearScaling(mob);
            return;
        }

        Category category = EntityClassifier.category(mob);
        mob.setData(ScalingAttachments.IS_BOSS.get(), category != Category.COMMON);
        double modMult = modMultiplier(mob);
        int players = nearbyPlayers(mob, category);
        double damageMult = tierDamage(tier, category) * playerMultiplier(players, damageExponent(category)) * modMult;
        double healthMult = tierHealth(tier, category) * playerMultiplier(players, healthExponent(category)) * modMult;
        double armorMult = tierArmor(tier, category) * modMult;

        float current = mob.getData(ScalingAttachments.DAMAGE_MULTIPLIER.get());
        boolean changed = Math.abs(damageMult - current) >= 1e-4;

        float healthPct = mob.getHealth() / mob.getMaxHealth();
        if (ScalingConfig.scaleMaxHealth()) {
            AttributeScaler.applyMaxHealth(mob, healthMult);
        }
        if (ScalingConfig.scaleArmor()) {
            AttributeScaler.applyArmor(mob, armorMult, armorCap(category));
        }

        if (changed) {
            mob.setData(ScalingAttachments.DAMAGE_MULTIPLIER.get(), (float) damageMult);
            ScalingConfig.debug("Reescalado {} por jogadores próximos (vida x{}, dano x{}, armadura x{})", mob.getName().getString(), healthMult, damageMult, armorMult);
        }
        if (ScalingConfig.scaleMaxHealth()) {
            mob.setHealth(healthPct * mob.getMaxHealth());
        }
    }

    /** Tick global para limpar exclusões e, quando ativada, reavaliar a escala por jogadores. */
    public static void onServerTick(MinecraftServer server) {
        if (!ScalingConfig.isEnabled()) {
            return;
        }
        if (server.getTickCount() % 40 != 0) {
            return;
        }

        for (ServerLevel level : server.getAllLevels()) {
            for (Entity e : level.getAllEntities()) {
                if (e instanceof Mob mob && !mob.getData(ScalingAttachments.SCALED_TIER.get()).isEmpty()) {
                    if (!EntityClassifier.shouldScale(mob)) {
                        clearScaling(mob);
                    } else if (ScalingConfig.playerScalingEnabled() && ScalingConfig.playerScalingDynamic()) {
                        recomputePlayerScaling(mob);
                    }
                }
            }
        }
    }

    private static void clearScaling(Mob mob) {
        float healthPct = mob.getHealth() / mob.getMaxHealth();
        AttributeScaler.applyMaxHealth(mob, 1.0);
        AttributeScaler.applyArmor(mob, 1.0, Double.MAX_VALUE);
        if (mob.isAlive()) {
            mob.setHealth(Math.max(1.0F, healthPct * mob.getMaxHealth()));
        }
        mob.removeData(ScalingAttachments.SCALED_TIER.get());
        mob.removeData(ScalingAttachments.DAMAGE_MULTIPLIER.get());
        mob.removeData(ScalingAttachments.IS_BOSS.get());
    }

    private static double tierHealth(String tier, Category category) {
        return switch (category) {
            case COMMON -> ScalingConfig.maxHealthMultiplier(tier);
            case MINI_BOSS -> ScalingConfig.miniBossMaxHealthMultiplier(tier);
            case BOSS -> ScalingConfig.bossMaxHealthMultiplier(tier);
            case WORLD_BOSS -> ScalingConfig.worldBossMaxHealthMultiplier(tier);
        };
    }

    private static double tierDamage(String tier, Category category) {
        return switch (category) {
            case COMMON -> ScalingConfig.attackDamageMultiplier(tier);
            case MINI_BOSS -> ScalingConfig.miniBossAttackDamageMultiplier(tier);
            case BOSS -> ScalingConfig.bossAttackDamageMultiplier(tier);
            case WORLD_BOSS -> ScalingConfig.worldBossAttackDamageMultiplier(tier);
        };
    }

    private static double tierArmor(String tier, Category category) {
        return switch (category) {
            case COMMON -> ScalingConfig.armorMultiplier(tier);
            case MINI_BOSS -> ScalingConfig.miniBossArmorMultiplier(tier);
            case BOSS -> ScalingConfig.bossArmorMultiplier(tier);
            case WORLD_BOSS -> ScalingConfig.worldBossArmorMultiplier(tier);
        };
    }

    private static double armorCap(Category category) {
        return category == Category.COMMON ? ScalingConfig.mobArmorCap() : ScalingConfig.bossArmorCap();
    }

    /** Multiplicador do mod (vanilla vs outros mods vs overrides por mod). */
    private static double modMultiplier(Mob mob) {
        return ScalingConfig.modMultiplier(EntityClassifier.entityId(mob));
    }

    private static int nearbyPlayers(Mob mob, Category category) {
        if (!ScalingConfig.playerScalingEnabled() || category == Category.COMMON) {
            return 1;
        }
        double radius = ScalingConfig.playerScalingRadius();
        AABB box = mob.getBoundingBox().inflate(radius);
        int nearby = 0;
        for (Player p : mob.level().players()) {
            if (!p.isSpectator() && p.isAlive() && box.contains(p.getX(), p.getY(), p.getZ())) {
                nearby++;
            }
        }
        return Math.max(1, nearby);
    }

    private static double playerMultiplier(int players, double exponent) {
        return Math.pow(players, exponent);
    }

    private static double healthExponent(Category category) {
        return ScalingConfig.playerHealthExponent(categoryKey(category));
    }

    private static double damageExponent(Category category) {
        return ScalingConfig.playerDamageExponent(categoryKey(category));
    }

    private static String categoryKey(Category category) {
        return switch (category) {
            case COMMON -> "common";
            case MINI_BOSS -> "mini_boss";
            case BOSS -> "boss";
            case WORLD_BOSS -> "world_boss";
        };
    }
}
