package com.draco.superpowers.power;

import com.draco.superpowers.SuperpowersMod;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

public enum PowerType {
    FLIGHT(
        "flight", "Flight", 0xFF38BDF8,
        "Hold: Spin Flight", "Sonic Boom",
        0.0f, 30.0f, 0, 80
    ),
    SPEED(
        "speed", "Super Speed", 0xFFFACC15,
        "Hyper Speed", "Time-Blur Blitz",
        0.0f, 35.0f, 0, 100
    ),
    STRENGTH(
        "strength", "Titan Strength", 0xFFF97316,
        "Titan Aura", "Crater Slam",
        0.0f, 40.0f, 0, 120
    ),
    ELEMENTAL(
        "elemental", "Elemental", 0xFFF43F5E,
        "Inferno Blast", "Storm Call",
        14.0f, 42.0f, 25, 110
    ),
    PHASING(
        "phasing", "Phasing & Stealth", 0xFFA855F7,
        "True Invisibility", "Phase Shift",
        0.0f, 32.0f, 0, 110
    ),
    JEAN_GREY(
        "jean_grey", "Jean Grey", 0xFFF472B6,
        "Mind Reading", "Mind Control",
        0.0f, 45.0f, 0, 140
    );

    private final String id;
    private final String displayName;
    private final int argbColor;
    private final String primaryLabel;
    private final String secondaryLabel;
    private final float primaryCost;
    private final float secondaryCost;
    private final int primaryCooldownTicks;
    private final int secondaryCooldownTicks;

    PowerType(
        String id, String displayName, int argbColor,
        String primaryLabel, String secondaryLabel,
        float primaryCost, float secondaryCost,
        int primaryCooldownTicks, int secondaryCooldownTicks
    ) {
        this.id = id;
        this.displayName = displayName;
        this.argbColor = argbColor;
        this.primaryLabel = primaryLabel;
        this.secondaryLabel = secondaryLabel;
        this.primaryCost = primaryCost;
        this.secondaryCost = secondaryCost;
        this.primaryCooldownTicks = primaryCooldownTicks;
        this.secondaryCooldownTicks = secondaryCooldownTicks;
    }

    public String id() { return id; }
    public String displayName() { return displayName; }
    public int argbColor() { return argbColor; }
    public int rgbColor() { return argbColor & 0xFFFFFF; }
    public String primaryLabel() { return primaryLabel; }
    public String secondaryLabel() { return secondaryLabel; }

    public ResourceLocation hudIcon() {
        return SuperpowersMod.id("textures/gui/powers/" + id + ".png");
    }

    public float primaryEnergyCost(int tier) {
        if (primaryCost <= 0f) return 0f;
        return Math.max(4f, primaryCost - (tier - 1) * 3f);
    }

    public float secondaryEnergyCost(int tier) {
        if (secondaryCost <= 0f) return 0f;
        return Math.max(12f, secondaryCost - (tier - 1) * 6f);
    }

    public int primaryCooldown(int tier) {
        if (primaryCooldownTicks <= 0) return 0;
        return Math.max(10, primaryCooldownTicks - (tier - 1) * 5);
    }

    public int secondaryCooldown(int tier) {
        if (secondaryCooldownTicks <= 0) return 0;
        return Math.max(35, secondaryCooldownTicks - (tier - 1) * 18);
    }

    public DustParticleOptions dust(float scale) {
        float r = ((argbColor >> 16) & 0xFF) / 255.0f;
        float g = ((argbColor >> 8) & 0xFF) / 255.0f;
        float b = (argbColor & 0xFF) / 255.0f;
        return new DustParticleOptions(new Vector3f(r, g, b), scale);
    }

    public static PowerType byId(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        for (PowerType p : values()) {
            if (p.id.equalsIgnoreCase(raw)) return p;
        }
        return null;
    }
}
