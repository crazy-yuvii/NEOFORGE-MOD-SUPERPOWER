package com.draco.superpowers.client;

import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.network.MindReadPayload;
import com.draco.superpowers.network.SyncAnimPayload;
import com.draco.superpowers.network.SyncPowerDataPayload;
import com.draco.superpowers.power.AnimationType;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ClientPowerState {
    public static final class AnimInstance {
        public AnimationType type = AnimationType.NONE;
        public int ageTicks = 0;
        public int maxDurationTicks = 0; // 0 = continuous
        public float spinAccumDeg = 0.0f;
        public float flyBlend = 0.0f;
        public float bankDeg = 0.0f;
        public float lastYaw = 0.0f;
    }

    private static final Map<UUID, PlayerPowerData> POWER_MAP = new HashMap<>();
    private static final Map<UUID, AnimInstance> ANIM_MAP = new HashMap<>();

    private static int localPrimaryCd = 0;
    private static int localPrimaryCdMax = 0;
    private static int localSecondaryCd = 0;
    private static int localSecondaryCdMax = 0;
    private static MindReadPayload mindRead = MindReadPayload.EMPTY;
    private static boolean hudVisible = true;

    public static void handlePowerSync(SyncPowerDataPayload payload) {
        POWER_MAP.put(payload.playerUuid(), payload.data());
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getUUID().equals(payload.playerUuid())) {
            localPrimaryCd = payload.primaryCdTicks();
            localPrimaryCdMax = payload.primaryCdMax();
            localSecondaryCd = payload.secondaryCdTicks();
            localSecondaryCdMax = payload.secondaryCdMax();
        }
    }

    public static void handleAnimSync(SyncAnimPayload payload) {
        AnimInstance inst = ANIM_MAP.computeIfAbsent(payload.playerUuid(), k -> new AnimInstance());
        AnimationType next = AnimationType.byId(payload.animId());
        if (inst.type != next) {
            inst.type = next;
            inst.ageTicks = 0;
            inst.maxDurationTicks = payload.durationTicks();
            if (next != AnimationType.SPIN_CHARGE) {
                inst.spinAccumDeg = 0f;
            }
        } else {
            inst.maxDurationTicks = payload.durationTicks();
        }
    }

    public static void handleMindRead(MindReadPayload payload) {
        mindRead = payload;
    }

    public static PlayerPowerData getData(UUID uuid) {
        return POWER_MAP.getOrDefault(uuid, PlayerPowerData.EMPTY);
    }

    public static AnimInstance getAnim(UUID uuid) {
        return ANIM_MAP.computeIfAbsent(uuid, k -> new AnimInstance());
    }

    public static int getLocalPrimaryCd() { return localPrimaryCd; }
    public static int getLocalPrimaryCdMax() { return localPrimaryCdMax; }
    public static int getLocalSecondaryCd() { return localSecondaryCd; }
    public static int getLocalSecondaryCdMax() { return localSecondaryCdMax; }
    public static MindReadPayload getMindRead() { return mindRead; }

    public static boolean isHudVisible() { return hudVisible; }
    public static void toggleHudVisible() { hudVisible = !hudVisible; }

    public static void tick() {
        if (localPrimaryCd > 0) localPrimaryCd--;
        if (localSecondaryCd > 0) localSecondaryCd--;

        for (var entry : ANIM_MAP.entrySet()) {
            AnimInstance a = entry.getValue();
            if (a.type != AnimationType.NONE) {
                a.ageTicks++;
                if (a.maxDurationTicks > 0 && a.ageTicks >= a.maxDurationTicks) {
                    a.type = AnimationType.NONE;
                    a.ageTicks = 0;
                    a.maxDurationTicks = 0;
                }
            }
        }
    }

    public static void clear() {
        POWER_MAP.clear();
        ANIM_MAP.clear();
        mindRead = MindReadPayload.EMPTY;
        localPrimaryCd = 0;
        localSecondaryCd = 0;
    }
}
