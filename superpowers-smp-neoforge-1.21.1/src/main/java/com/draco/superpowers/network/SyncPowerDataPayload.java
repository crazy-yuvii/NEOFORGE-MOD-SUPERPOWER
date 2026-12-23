package com.draco.superpowers.network;

import com.draco.superpowers.SuperpowersMod;
import com.draco.superpowers.data.PlayerPowerData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public record SyncPowerDataPayload(
    UUID playerUuid,
    PlayerPowerData data,
    int primaryCdTicks,
    int primaryCdMax,
    int secondaryCdTicks,
    int secondaryCdMax
) implements CustomPacketPayload {

    public static final Type<SyncPowerDataPayload> TYPE = new Type<>(SuperpowersMod.id("sync_power_data"));

    public static final StreamCodec<FriendlyByteBuf, SyncPowerDataPayload> STREAM_CODEC = StreamCodec.of(
        (buf, msg) -> {
            buf.writeUUID(msg.playerUuid);
            PlayerPowerData d = msg.data;
            buf.writeVarInt(d.powerTiers().size());
            for (var e : d.powerTiers().entrySet()) {
                buf.writeUtf(e.getKey());
                buf.writeVarInt(e.getValue());
            }
            buf.writeUtf(d.activePowerId());
            buf.writeBoolean(d.flightActive());
            buf.writeBoolean(d.speedAuraActive());
            buf.writeBoolean(d.strengthAuraActive());
            buf.writeBoolean(d.invisibilityActive());
            buf.writeBoolean(d.mindReadActive());
            buf.writeBoolean(d.flameAuraActive());
            buf.writeVarInt(d.spinChargeTicks());
            buf.writeVarInt(d.flightBoostTicks());
            buf.writeVarInt(d.phasingTicks());
            buf.writeVarInt(d.suppressedTicks());
            buf.writeFloat(d.energy());
            buf.writeVarInt(msg.primaryCdTicks);
            buf.writeVarInt(msg.primaryCdMax);
            buf.writeVarInt(msg.secondaryCdTicks);
            buf.writeVarInt(msg.secondaryCdMax);
        },
        buf -> {
            UUID uuid = buf.readUUID();
            int size = buf.readVarInt();
            Map<String, Integer> tiers = new LinkedHashMap<>();
            for (int i = 0; i < size; i++) {
                tiers.put(buf.readUtf(), buf.readVarInt());
            }
            String active = buf.readUtf();
            boolean flight = buf.readBoolean();
            boolean speed = buf.readBoolean();
            boolean strength = buf.readBoolean();
            boolean invis = buf.readBoolean();
            boolean mindRead = buf.readBoolean();
            boolean flame = buf.readBoolean();
            int spin = buf.readVarInt();
            int boost = buf.readVarInt();
            int phase = buf.readVarInt();
            int supp = buf.readVarInt();
            float energy = buf.readFloat();
            int pCd = buf.readVarInt();
            int pMax = buf.readVarInt();
            int sCd = buf.readVarInt();
            int sMax = buf.readVarInt();
            PlayerPowerData data = new PlayerPowerData(
                Collections.unmodifiableMap(tiers), active,
                flight, speed, strength, invis, mindRead, flame,
                spin, boost, phase, supp, energy
            );
            return new SyncPowerDataPayload(uuid, data, pCd, pMax, sCd, sMax);
        }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(SyncPowerDataPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientNetworkBridge.onSyncPowerData(payload));
    }
}
