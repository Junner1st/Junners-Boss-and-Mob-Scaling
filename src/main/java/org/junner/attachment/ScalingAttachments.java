package org.junner.attachment;

import com.mojang.serialization.Codec;
import org.junner.JunnersBossAndMobScaling;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Anexos (attachments) persistentes usados para deduplicar e reaplicar o scaling.
 * <p>
 * Diferente do Apotheosis (que guarda apenas um booleano {@code TIER_AUGMENTS_APPLIED}), guardamos o
 * <b>tier aplicado</b> e o <b>multiplicador de dano</b>, permitindo reaplicar os modificadores de forma
 * idempotente após save/load, chunk load, teletransporte e troca de dimensão — mesmo sem persistência de
 * modificadores de atributo no NeoForge.
 */
public final class ScalingAttachments {

    private static final String LEGACY_MODID = "apothboss_scaling";
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, JunnersBossAndMobScaling.MODID);

    /**
     * Nome do tier aplicado à entidade (ex.: "pinnacle"). Vazio ("" ) significa que a entidade ainda não foi escalada.
     * Persistido para permitir reaplicação idempotente independente de jogador próximo.
     */
    public static final Supplier<AttachmentType<String>> SCALED_TIER =
        ATTACHMENT_TYPES.register("scaled_tier", () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).build());

    /**
     * Multiplicador de dano resolvido para a entidade (1.0 = sem escala). Lido no evento de dano.
     * Persistido para sobreviver a reload.
     */
    public static final Supplier<AttachmentType<Float>> DAMAGE_MULTIPLIER =
        ATTACHMENT_TYPES.register("damage_multiplier", () -> AttachmentType.builder(() -> 1.0F).serialize(Codec.FLOAT).build());

    /**
     * Marcador de boss legado, mantido para compatibilidade com saves anteriores.
     * A categoria atual é sempre recalculada pelo EntityClassifier.
     */
    public static final Supplier<AttachmentType<Boolean>> IS_BOSS =
        ATTACHMENT_TYPES.register("is_boss", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());

    private ScalingAttachments() {}

    public static void register(IEventBus bus) {
        // Resolve attachment IDs written before the mod ID changed to their current types.
        for (String name : new String[] { "scaled_tier", "damage_multiplier", "is_boss" }) {
            ATTACHMENT_TYPES.addAlias(
                ResourceLocation.fromNamespaceAndPath(LEGACY_MODID, name),
                ResourceLocation.fromNamespaceAndPath(JunnersBossAndMobScaling.MODID, name));
        }
        ATTACHMENT_TYPES.register(bus);
    }
}
