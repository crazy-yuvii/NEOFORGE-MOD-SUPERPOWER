package com.draco.superpowers.client;

import com.draco.superpowers.SuperpowersMod;
import com.draco.superpowers.client.renderer.FallingMeteorRenderer;
import com.draco.superpowers.client.renderer.MeteorCoreRenderer;
import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.entity.ModEntities;
import com.draco.superpowers.network.ClientNetworkBridge;
import com.draco.superpowers.network.PowerActionPayload;
import com.draco.superpowers.power.PowerType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ClientEvents {
    @EventBusSubscriber(modid = SuperpowersMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            ClientNetworkBridge.registerHandlers(
                ClientPowerState::handlePowerSync,
                ClientPowerState::handleAnimSync,
                ClientPowerState::handleMindRead
            );
        }

        @SubscribeEvent
        public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
            event.register(ModKeybinds.PRIMARY);
            event.register(ModKeybinds.SECONDARY);
            event.register(ModKeybinds.SWAP);
            event.register(ModKeybinds.TOGGLE_HUD);
        }

        @SubscribeEvent
        public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
            event.registerAboveAll(SuperpowersMod.id("power_hud"), PowerHudOverlay::render);
        }

        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.FALLING_METEOR.get(), FallingMeteorRenderer::new);
            event.registerEntityRenderer(ModEntities.METEOR_CORE.get(), MeteorCoreRenderer::new);
        }
    }

    @EventBusSubscriber(modid = SuperpowersMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class GameBus {
        private static boolean primaryWasDown = false;
        private static final Set<UUID> PUSHED_POSE = new HashSet<>();
        private static final Map<UUID, SpinChargeSoundInstance> ACTIVE_SPIN_SOUNDS = new HashMap<>();

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            ClientPowerState.tick();
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;

            // Manage dynamic 3-second pitch-ramping spin sound for every player nearby
            for (Player p : mc.level.players()) {
                PlayerPowerData pd = ClientPowerState.getData(p.getUUID());
                SpinChargeSoundInstance cur = ACTIVE_SPIN_SOUNDS.get(p.getUUID());
                if (pd.isSpinCharging()) {
                    if (cur == null || cur.isStopped()) {
                        SpinChargeSoundInstance next = new SpinChargeSoundInstance(p);
                        mc.getSoundManager().play(next);
                        ACTIVE_SPIN_SOUNDS.put(p.getUUID(), next);
                    }
                } else if (cur != null) {
                    ACTIVE_SPIN_SOUNDS.remove(p.getUUID());
                }
            }

            if (mc.screen != null) return;

            // Handle Primary Key (Hold + Release for Flight Spin-Up; Instant Tap for other powers)
            boolean isDown = ModKeybinds.PRIMARY.isDown();
            if (isDown && !primaryWasDown) {
                PacketDistributor.sendToServer(new PowerActionPayload(PowerActionPayload.PRIMARY_HOLD_START));
            } else if (!isDown && primaryWasDown) {
                PacketDistributor.sendToServer(new PowerActionPayload(PowerActionPayload.PRIMARY_HOLD_RELEASE));
            }
            primaryWasDown = isDown;

            // Drain any click count so buffer stays clean
            while (ModKeybinds.PRIMARY.consumeClick()) {}

            while (ModKeybinds.SECONDARY.consumeClick()) {
                PacketDistributor.sendToServer(new PowerActionPayload(PowerActionPayload.SECONDARY_TAP));
            }
            while (ModKeybinds.SWAP.consumeClick()) {
                PacketDistributor.sendToServer(new PowerActionPayload(PowerActionPayload.SWAP_POWER));
            }
            while (ModKeybinds.TOGGLE_HUD.consumeClick()) {
                ClientPowerState.toggleHudVisible();
                mc.player.displayClientMessage(
                    Component.literal("Power HUD: " + (ClientPowerState.isHudVisible() ? "VISIBLE" : "HIDDEN"))
                        .withStyle(ChatFormatting.GRAY),
                    true
                );
            }
        }

        @SubscribeEvent
        public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
            Player player = event.getEntity();
            PlayerPowerData data = ClientPowerState.getData(player.getUUID());

            // True Invisibility: completely hides player body, armor, cape & held items!
            if (!data.isSuppressed() && data.invisibilityActive() && data.hasPower(PowerType.PHASING)) {
                event.setCanceled(true);
                return;
            }

            event.getPoseStack().pushPose();
            PUSHED_POSE.add(player.getUUID());
            PlayerAnimController.applyBodyTransform(player, event.getPoseStack(), event.getPartialTick());
        }

        @SubscribeEvent
        public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
            if (PUSHED_POSE.remove(event.getEntity().getUUID())) {
                event.getPoseStack().popPose();
            }
        }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientPowerState.clear();
            ACTIVE_SPIN_SOUNDS.clear();
            PUSHED_POSE.clear();
            primaryWasDown = false;
        }
    }
}
