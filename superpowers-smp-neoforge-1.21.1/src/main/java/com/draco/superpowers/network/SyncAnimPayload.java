package com.draco.superpowers.network;

import com.draco.superpowers.SuperpowersMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record SyncAnimPayload(UUID playerUuid, int animId, int durationTicks) implements CustomPacketPayload {
    public static final Type<SyncAnimPayload> TYPE = new Type<>(SuperpowersMod.id("sync_anim"));

    public static final StreamCodec<FriendlyByteBuf, SyncAnimPayload> STREAM_CODEC = StreamCodec.of(
        (buf, msg) -> {
            buf.writeUUID(msg.playerUuid);
            buf.writeVarInt(msg.animId);
            buf.writeVarInt(msg.durationTicks);
        },
        buf -> new SyncAnimPayload(buf.readUUID(), buf.readVarInt(), buf.readVarInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(SyncAnimPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientNetworkBridge.onSyncAnim(payload));
    }
}
