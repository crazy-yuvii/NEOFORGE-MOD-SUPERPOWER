package com.draco.superpowers.network;

import java.util.function.Consumer;

/**
 * Clean client-side callback bridge so common networking classes never directly import client-only Minecraft classes.
 */
public final class ClientNetworkBridge {
    private static Consumer<SyncPowerDataPayload> powerDataHandler = p -> {};
    private static Consumer<SyncAnimPayload> animHandler = p -> {};
    private static Consumer<MindReadPayload> mindReadHandler = p -> {};

    public static void registerHandlers(
        Consumer<SyncPowerDataPayload> powerData,
        Consumer<SyncAnimPayload> anim,
        Consumer<MindReadPayload> mindRead
    ) {
        powerDataHandler = powerData;
        animHandler = anim;
        mindReadHandler = mindRead;
    }

    public static void onSyncPowerData(SyncPowerDataPayload payload) {
        powerDataHandler.accept(payload);
    }

    public static void onSyncAnim(SyncAnimPayload payload) {
        animHandler.accept(payload);
    }

    public static void onMindRead(MindReadPayload payload) {
        mindReadHandler.accept(payload);
    }
}
