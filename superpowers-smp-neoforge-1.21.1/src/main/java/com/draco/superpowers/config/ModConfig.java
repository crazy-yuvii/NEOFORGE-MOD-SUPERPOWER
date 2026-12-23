package com.draco.superpowers.config;

import com.draco.superpowers.SuperpowersMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FMLPaths.CONFIGDIR.get().resolve("superpowerssmp.json");

    public static ModConfig INSTANCE = new ModConfig();

    public boolean pvpDropOrbOnDeath = true;
    public boolean allowBlockGriefing = false;
    public int maxPowerTier = 3;
    public int ritualSeconds = 8;
    public float energyRegenMultiplier = 1.25f;
    public float energyCostMultiplier = 1.0f;

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                String raw = Files.readString(CONFIG_PATH);
                ModConfig loaded = GSON.fromJson(raw, ModConfig.class);
                if (loaded != null) {
                    INSTANCE = loaded;
                }
            } catch (Exception e) {
                SuperpowersMod.LOGGER.warn("Failed to read superpowerssmp.json, using defaults.", e);
            }
        }
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(INSTANCE));
        } catch (IOException e) {
            SuperpowersMod.LOGGER.warn("Failed to save superpowerssmp.json.", e);
        }
    }
}
