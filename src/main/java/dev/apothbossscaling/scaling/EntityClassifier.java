package dev.apothbossscaling.scaling;

import dev.apothbossscaling.config.ScalingConfig;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;

/**
 * Classifica entidades em três categorias de boss ou como mob comum.
 * <p>
 * <ul>
 * <li>World boss e mini-boss: listas manuais, nessa ordem de prioridade.</li>
 * <li>Boss: lista manual {@code boss_entities} ou entidade que possui um {@link ServerBossEvent}.</li>
 * <li>Mob comum: hostil ({@link Monster}) que não é boss.</li>
 * <li>Animais passivos/neutros fora das listas e sem boss bar não são escalados.</li>
 * </ul>
 */
public final class EntityClassifier {

    public enum Category { COMMON, MINI_BOSS, BOSS, WORLD_BOSS }

    private static final ClassValue<List<Field>> BOSS_BAR_FIELDS = new ClassValue<>() {
        @Override
        protected List<Field> computeValue(Class<?> type) {
            List<Field> fields = new ArrayList<>();
            for (Class<?> current = type; current != null; current = current.getSuperclass()) {
                for (Field field : current.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers())
                        && ServerBossEvent.class.isAssignableFrom(field.getType()) && field.trySetAccessible()) {
                        fields.add(field);
                    }
                }
            }
            return List.copyOf(fields);
        }
    };

    private EntityClassifier() {}

    public static boolean isBoss(Mob mob) {
        return category(mob) != Category.COMMON;
    }

    /** Explicit lists take precedence over the default boss-bar classification. */
    public static Category category(Mob mob) {
        String id = entityId(mob);
        if (ScalingConfig.worldBossEntities().contains(id)) {
            return Category.WORLD_BOSS;
        }
        if (ScalingConfig.miniBossEntities().contains(id)) {
            return Category.MINI_BOSS;
        }
        if (ScalingConfig.bossEntities().contains(id)) {
            return Category.BOSS;
        }
        for (Field field : BOSS_BAR_FIELDS.get(mob.getClass())) {
            try {
                if (field.get(mob) instanceof ServerBossEvent) {
                    return Category.BOSS;
                }
            } catch (IllegalAccessException ignored) {
                // Outros campos acessíveis ainda podem conter o boss bar.
            }
        }
        return Category.COMMON;
    }

    /**
     * Decide se a entidade deve ser escalada, respeitando exclusões e os toggles boss/mob comum.
     */
    public static boolean shouldScale(Mob mob) {
        if (ScalingConfig.excludedEntities().contains(entityId(mob))) {
            return false;
        }
        if (isBoss(mob)) {
            return ScalingConfig.scaleBosses();
        }
        return mob instanceof Monster && ScalingConfig.scaleCommonMobs();
    }

    public static String entityId(Mob mob) {
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        return key == null ? "" : key.toString();
    }
}
