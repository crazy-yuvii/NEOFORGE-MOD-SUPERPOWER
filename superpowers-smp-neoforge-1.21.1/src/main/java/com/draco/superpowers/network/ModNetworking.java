package com.draco.superpowers.network;

import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.power.AnimationType;
import com.draco.superpowers.power.PowerManager;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworking {
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("2");
        registrar.playToServer(PowerActionPayload.TYPE, PowerActionPayload.STREAM_CODEC, PowerActionPayload::handleServer);
        registrar.playToClient(SyncPowerDataPayload.TYPE, SyncPowerDataPayload.STREAM_CODEC, SyncPowerDataPayload::handleClient);
        registrar.playToClient(SyncAnimPayload.TYPE, SyncAnimPayload.STREAM_CODEC, SyncAnimPayload::handleClient);
        registrar.playToClient(MindReadPayload.TYPE, MindReadPayload.STREAM_CODEC, MindReadPayload::handleClient);
    }

    public static void syncPowerData(ServerPlayer player, PlayerPowerData data) {
        int[] cds = PowerManager.getActiveCooldownInfo(player, data);
        SyncPowerDataPayload payload = new SyncPowerDataPayload(
            player.getUUID(), data, cds[0], cds[1], cds[2], cds[3]
        );
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, payload);
    }

    public static void syncPowerDataTo(ServerPlayer viewer, ServerPlayer target, PlayerPowerData data) {
        int[] cds = PowerManager.getActiveCooldownInfo(target, data);
        PacketDistributor.sendToPlayer(viewer, new SyncPowerDataPayload(
            target.getUUID(), data, cds[0], cds[1], cds[2], cds[3]
        ));
    }

    public static void broadcastAnim(ServerPlayer player, AnimationType anim, int durationTicks) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
            player,
            new SyncAnimPayload(player.getUUID(), anim.id(), durationTicks)
        );
    }

    public static void sendMindRead(ServerPlayer player, MindReadPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }
}
