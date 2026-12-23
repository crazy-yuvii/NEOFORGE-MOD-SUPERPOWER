package com.draco.superpowers;

import com.draco.superpowers.command.PowerCommands;
import com.draco.superpowers.config.ModConfig;
import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.entity.ModEntities;
import com.draco.superpowers.item.ModCreativeTabs;
import com.draco.superpowers.item.ModItems;
import com.draco.superpowers.network.ModNetworking;
import com.draco.superpowers.power.MeteorManager;
import com.draco.superpowers.power.PowerEventHandlers;
import com.draco.superpowers.power.PowerManager;
import com.draco.superpowers.power.RitualManager;
import com.draco.superpowers.sound.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(SuperpowersMod.MOD_ID)
public final class SuperpowersMod {
    public static final String MOD_ID = "superpowerssmp";
    public static final Logger LOGGER = LoggerFactory.getLogger("SuperpowersSMP");

    public SuperpowersMod(IEventBus modEventBus, ModContainer modContainer) {
        ModConfig.load();

        ModSounds.SOUNDS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModCreativeTabs.TABS.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        ModAttachments.ATTACHMENTS.register(modEventBus);

        modEventBus.addListener(ModNetworking::registerPayloads);

        NeoForge.EVENT_BUS.addListener(this::onServerTick);
        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);
        PowerEventHandlers.register(NeoForge.EVENT_BUS);

        LOGGER.info("Superpowers SMP 2.0 (NeoForge 1.21.1) initialized!");
    }

    private void onServerTick(ServerTickEvent.Post event) {
        PowerManager.tickServer(event.getServer());
        RitualManager.tickServer(event.getServer());
        MeteorManager.tickServer(event.getServer());
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        PowerCommands.register(event.getDispatcher());
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
