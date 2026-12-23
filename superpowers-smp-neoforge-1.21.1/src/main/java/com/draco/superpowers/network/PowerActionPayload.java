package com.draco.superpowers.network;

import com.draco.superpowers.SuperpowersMod;
import com.draco.superpowers.power.PowerManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PowerActionPayload(int actionId) implements CustomPacketPayload {
    public static final int PRIMARY_TAP = 0;
    public static final int PRIMARY_HOLD_START = 1;
    public static final int PRIMARY_HOLD_RELEASE = 2;
    public static final int SECONDARY_TAP = 3;
    public static final int SWAP_POWER = 4;

    public static final Type<PowerActionPayload> TYPE = new Type<>(SuperpowersMod.id("power_action"));

    public static final StreamCodec<ByteBuf, PowerActionPayload> STREAM_CODEC =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, PowerActionPayload::actionId, PowerActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(PowerActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sp) {
                PowerManager.handleAction(sp, payload.actionId());
            }
        });
    }
}
