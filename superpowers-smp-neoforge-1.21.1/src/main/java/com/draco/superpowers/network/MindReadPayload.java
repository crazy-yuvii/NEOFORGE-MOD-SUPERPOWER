package com.draco.superpowers.network;

import com.draco.superpowers.SuperpowersMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record MindReadPayload(
    boolean hasTarget,
    String targetName,
    float health,
    float maxHealth,
    int armor,
    String heldItem,
    String targetPower
) implements CustomPacketPayload {

    public static final MindReadPayload EMPTY = new MindReadPayload(false, "", 0, 0, 0, "", "");

    public static final Type<MindReadPayload> TYPE = new Type<>(SuperpowersMod.id("mind_read"));

    public static final StreamCodec<FriendlyByteBuf, MindReadPayload> STREAM_CODEC = StreamCodec.of(
        (buf, msg) -> {
            buf.writeBoolean(msg.hasTarget);
            buf.writeUtf(msg.targetName);
            buf.writeFloat(msg.health);
            buf.writeFloat(msg.maxHealth);
            buf.writeVarInt(msg.armor);
            buf.writeUtf(msg.heldItem);
            buf.writeUtf(msg.targetPower);
        },
        buf -> new MindReadPayload(
            buf.readBoolean(),
            buf.readUtf(),
            buf.readFloat(),
            buf.readFloat(),
            buf.readVarInt(),
            buf.readUtf(),
            buf.readUtf()
        )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(MindReadPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientNetworkBridge.onMindRead(payload));
    }
}
