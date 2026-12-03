package org.junner.net;

import org.junner.JunnersBossAndMobScaling;
import org.junner.config.ScalingConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registro e helpers de rede do mod.
 */
@EventBusSubscriber(modid = JunnersBossAndMobScaling.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class Network {

    private Network() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        // ".optional()" permite que clientes sem o mod entrem; o envio deve verificar o canal negociado.
        PayloadRegistrar registrar = event.registrar("1").optional();
        registrar.playToClient(ConfigSnapshotPayload.TYPE, ConfigSnapshotPayload.STREAM_CODEC, ConfigSnapshotPayload::handle);
        registrar.playToServer(ConfigUpdatePayload.TYPE, ConfigUpdatePayload.STREAM_CODEC, ConfigUpdatePayload::handle);
        registrar.playToServer(RequestSnapshotPayload.TYPE, RequestSnapshotPayload.STREAM_CODEC, RequestSnapshotPayload::handle);
    }

    public static void sendSnapshot(ServerPlayer player) {
        if (!player.connection.hasChannel(ConfigSnapshotPayload.TYPE)) {
            return;
        }
        PacketDistributor.sendToPlayer(player, ScalingConfig.buildSnapshot(player));
    }

    public static void syncToAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            sendSnapshot(p);
        }
    }
}
