package org.junner;

import com.mojang.logging.LogUtils;
import org.junner.attachment.ScalingAttachments;
import org.junner.config.ScalingConfig;
import org.junner.event.ScalingEventHandler;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Junner's Boss and Mob Scaling.
 * <p>
 * Escala bosses e monstros de outros mods conforme o World Tier do Apotheosis.
 * Integra-se exclusivamente pela API pública do Apotheosis ({@code dev.shadowsoffire.apotheosis.tiers.WorldTier}).
 * O mod é server-side: todo o scaling ocorre no servidor e os atributos sincronizam automaticamente.
 */
@Mod(JunnersBossAndMobScaling.MODID)
public final class JunnersBossAndMobScaling {

    public static final String MODID = "junners_boss_and_mob_scaling";
    public static final String DISPLAY_NAME = "Junner's Boss and Mob Scaling";
    public static final String CONFIG_FILE_NAME = "junners_boss_and_mob_scaling.toml";

    public static final Logger LOGGER = LogUtils.getLogger();

    public JunnersBossAndMobScaling(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener((ModConfigEvent.Loading event) -> {
            ScalingConfig.migratePlayerScalingDefaults(event);
            ScalingConfig.removeTomlIndentation(event);
        });
        modEventBus.addListener((ModConfigEvent.Reloading event) -> ScalingConfig.removeTomlIndentation(event));
        ScalingConfig.register(modContainer);
        ScalingAttachments.register(modEventBus);
        NeoForge.EVENT_BUS.register(new ScalingEventHandler());
    }
}
