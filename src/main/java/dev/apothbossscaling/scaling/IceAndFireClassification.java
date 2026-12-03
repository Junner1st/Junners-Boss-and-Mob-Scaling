package dev.apothbossscaling.scaling;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.Set;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Monster;

/** Optional Ice and Fire CE rules; no classes from that mod are linked at runtime. */
final class IceAndFireClassification {
    private static final ClassValue<Methods> METHODS = new ClassValue<>() {
        @Override
        protected Methods computeValue(Class<?> type) {
            return new Methods(method(type, "getDragonStage"), method(type, "isAncient"), method(type, "getAgeScale"));
        }
    };
    private static final Set<String> DRAGONS = Set.of("fire_dragon", "ice_dragon", "lightning_dragon");
    private static final Set<String> SPECIAL_COMBAT = Set.of(
        "hydra", "sea_serpent", "deathworm", "gorgon", "cyclops", "dread_lich"
    );
    private static final Set<String> COMMON_COMBAT = Set.of(
        "siren", "cockatrice", "stymphalian_bird", "troll", "amphithere", "hippogryph",
        "ghost", "dread_thrall", "dread_ghoul", "dread_beast", "dread_scuttler",
        "dread_knight", "dread_horse"
    );

    private IceAndFireClassification() {}

    private record Methods(Optional<Method> dragonStage, Optional<Method> ancient, Optional<Method> wormScale) {}

    static boolean isIceAndFire(String id) {
        return id.startsWith("iceandfire:");
    }

    static boolean excluded(Mob mob, String id) {
        if (!isIceAndFire(id)) {
            return false;
        }
        if (mob instanceof TamableAnimal tamable && tamable.isTame()) {
            return true;
        }
        String path = id.substring("iceandfire:".length());
        if (DRAGONS.contains(path)) {
            return number(mob, "getDragonStage") < 3;
        }
        return !isCombat(mob, path);
    }

    static EntityClassifier.Category category(Mob mob, String id) {
        String path = id.substring("iceandfire:".length());
        if (DRAGONS.contains(path)) {
            double stage = number(mob, "getDragonStage");
            if (stage >= 5) return EntityClassifier.Category.WORLD_BOSS;
            if (stage == 4) return EntityClassifier.Category.BOSS;
            if (stage == 3) return EntityClassifier.Category.MINI_BOSS;
            return EntityClassifier.Category.COMMON;
        }
        return switch (path) {
            case "hydra" -> EntityClassifier.Category.BOSS;
            // Ice and Fire CE marks the rare 6–9 scale serpent as Ancient.
            case "sea_serpent" -> flag(mob, "isAncient")
                ? EntityClassifier.Category.BOSS : EntityClassifier.Category.MINI_BOSS;
            // The mod itself uses age scale > 3 for giant deathworm sounds and loot.
            case "deathworm" -> number(mob, "getAgeScale") > 3
                ? EntityClassifier.Category.MINI_BOSS : EntityClassifier.Category.COMMON;
            case "gorgon", "cyclops", "dread_lich" -> EntityClassifier.Category.MINI_BOSS;
            default -> EntityClassifier.Category.COMMON;
        };
    }

    static boolean commonCombat(Mob mob, String id) {
        return isCombat(mob, id.substring("iceandfire:".length()));
    }

    private static boolean isCombat(Mob mob, String path) {
        return DRAGONS.contains(path) || COMMON_COMBAT.contains(path)
            || SPECIAL_COMBAT.contains(path)
            || mob instanceof Monster;
    }

    private static double number(Mob mob, String name) {
        Object value = invoke(mob, name);
        return value instanceof Number number ? number.doubleValue() : -1;
    }

    private static boolean flag(Mob mob, String name) {
        return Boolean.TRUE.equals(invoke(mob, name));
    }

    private static Object invoke(Mob mob, String name) {
        Methods methods = METHODS.get(mob.getClass());
        Optional<Method> method = switch (name) {
            case "getDragonStage" -> methods.dragonStage();
            case "isAncient" -> methods.ancient();
            case "getAgeScale" -> methods.wormScale();
            default -> Optional.empty();
        };
        if (method.isEmpty()) return null;
        try {
            return method.get().invoke(mob);
        } catch (ReflectiveOperationException | SecurityException e) {
            return null;
        }
    }

    private static Optional<Method> method(Class<?> type, String name) {
        try {
            return Optional.of(type.getMethod(name));
        } catch (NoSuchMethodException | SecurityException e) {
            return Optional.empty();
        }
    }
}
