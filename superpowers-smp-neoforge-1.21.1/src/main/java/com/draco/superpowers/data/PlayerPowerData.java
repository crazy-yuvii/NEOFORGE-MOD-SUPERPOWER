package com.draco.superpowers.data;

import com.draco.superpowers.power.PowerType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record PlayerPowerData(
    Map<String, Integer> powerTiers,
    String activePowerId,
    boolean flightActive,
    boolean speedAuraActive,
    boolean strengthAuraActive,
    boolean invisibilityActive,
    boolean mindReadActive,
    boolean flameAuraActive,
    int spinChargeTicks,
    int flightBoostTicks,
    int phasingTicks,
    int suppressedTicks,
    float energy
) {
    public static final float MAX_ENERGY = 100.0f;
    public static final int SPIN_MAX_TICKS = 60; // Exact 3.0 seconds to maximum flight speed

    public static final PlayerPowerData EMPTY = new PlayerPowerData(
        Map.of(), "", false, false, false, false, false, false,
        0, 0, 0, 0, MAX_ENERGY
    );

    public static final Codec<PlayerPowerData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
        Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("tiers", Map.of()).forGetter(PlayerPowerData::powerTiers),
        Codec.STRING.optionalFieldOf("active", "").forGetter(PlayerPowerData::activePowerId),
        Codec.BOOL.optionalFieldOf("flight", false).forGetter(PlayerPowerData::flightActive),
        Codec.BOOL.optionalFieldOf("speed", false).forGetter(PlayerPowerData::speedAuraActive),
        Codec.BOOL.optionalFieldOf("strength", false).forGetter(PlayerPowerData::strengthAuraActive),
        Codec.BOOL.optionalFieldOf("invis", false).forGetter(PlayerPowerData::invisibilityActive),
        Codec.BOOL.optionalFieldOf("mind_read", false).forGetter(PlayerPowerData::mindReadActive),
        Codec.BOOL.optionalFieldOf("flame", false).forGetter(PlayerPowerData::flameAuraActive),
        Codec.INT.optionalFieldOf("spin", 0).forGetter(PlayerPowerData::spinChargeTicks),
        Codec.INT.optionalFieldOf("boost", 0).forGetter(PlayerPowerData::flightBoostTicks),
        Codec.INT.optionalFieldOf("phase", 0).forGetter(PlayerPowerData::phasingTicks),
        Codec.INT.optionalFieldOf("suppressed", 0).forGetter(PlayerPowerData::suppressedTicks),
        Codec.FLOAT.optionalFieldOf("energy", MAX_ENERGY).forGetter(PlayerPowerData::energy)
    ).apply(inst, PlayerPowerData::new));

    public int getTier(PowerType power) {
        if (power == null) return 0;
        return powerTiers.getOrDefault(power.id(), 0);
    }

    public boolean hasPower(PowerType power) {
        return getTier(power) > 0;
    }

    public List<PowerType> unlockedOrdered() {
        List<PowerType> out = new ArrayList<>();
        for (PowerType p : PowerType.values()) {
            if (hasPower(p)) out.add(p);
        }
        return out;
    }

    public PowerType activePower() {
        PowerType p = PowerType.byId(activePowerId);
        if (p != null && hasPower(p)) return p;
        List<PowerType> list = unlockedOrdered();
        return list.isEmpty() ? null : list.get(0);
    }

    public int totalPowerCount() {
        return unlockedOrdered().size();
    }

    public boolean isSuppressed() { return suppressedTicks > 0; }
    public boolean isPhasing() { return phasingTicks > 0 && !isSuppressed(); }
    public boolean isSpinCharging() { return spinChargeTicks > 0 && !isSuppressed(); }
    public float spinProgress() { return Math.min(1.0f, spinChargeTicks / (float) SPIN_MAX_TICKS); }

    public PlayerPowerData withAddedTier(PowerType power, int maxTier) {
        Map<String, Integer> copy = new LinkedHashMap<>(powerTiers);
        int next = Math.min(maxTier, copy.getOrDefault(power.id(), 0) + 1);
        copy.put(power.id(), next);
        return new PlayerPowerData(
            Collections.unmodifiableMap(copy), power.id(),
            flightActive, speedAuraActive, strengthAuraActive, invisibilityActive, mindReadActive, flameAuraActive,
            spinChargeTicks, flightBoostTicks, phasingTicks, suppressedTicks, MAX_ENERGY
        );
    }

    public PlayerPowerData withRemovedTier(PowerType power) {
        Map<String, Integer> copy = new LinkedHashMap<>(powerTiers);
        int cur = copy.getOrDefault(power.id(), 0);
        if (cur <= 1) copy.remove(power.id());
        else copy.put(power.id(), cur - 1);

        String nextActive = activePowerId;
        if (!copy.containsKey(nextActive)) {
            nextActive = copy.isEmpty() ? "" : copy.keySet().iterator().next();
        }
        return new PlayerPowerData(
            Collections.unmodifiableMap(copy), nextActive,
            copy.containsKey(PowerType.FLIGHT.id()) && flightActive,
            copy.containsKey(PowerType.SPEED.id()) && speedAuraActive,
            copy.containsKey(PowerType.STRENGTH.id()) && strengthAuraActive,
            copy.containsKey(PowerType.PHASING.id()) && invisibilityActive,
            copy.containsKey(PowerType.JEAN_GREY.id()) && mindReadActive,
            copy.containsKey(PowerType.ELEMENTAL.id()) && flameAuraActive,
            0, 0,
            copy.containsKey(PowerType.PHASING.id()) ? phasingTicks : 0,
            suppressedTicks, energy
        );
    }

    public PlayerPowerData withActivePower(PowerType power) {
        return new PlayerPowerData(
            powerTiers, power == null ? "" : power.id(),
            flightActive, speedAuraActive, strengthAuraActive, invisibilityActive, mindReadActive, flameAuraActive,
            spinChargeTicks, flightBoostTicks, phasingTicks, suppressedTicks, energy
        );
    }

    public PlayerPowerData withEnergy(float newEnergy) {
        return new PlayerPowerData(
            powerTiers, activePowerId,
            flightActive, speedAuraActive, strengthAuraActive, invisibilityActive, mindReadActive, flameAuraActive,
            spinChargeTicks, flightBoostTicks, phasingTicks, suppressedTicks,
            Math.max(0.0f, Math.min(MAX_ENERGY, newEnergy))
        );
    }

    public PlayerPowerData withStates(
        boolean flight, boolean speed, boolean strength, boolean invis, boolean mindRead, boolean flame,
        int spin, int boost, int phase, int suppressed, float newEnergy
    ) {
        return new PlayerPowerData(
            powerTiers, activePowerId,
            flight, speed, strength, invis, mindRead, flame,
            Math.max(0, spin), Math.max(0, boost), Math.max(0, phase), Math.max(0, suppressed),
            Math.max(0.0f, Math.min(MAX_ENERGY, newEnergy))
        );
    }
}
