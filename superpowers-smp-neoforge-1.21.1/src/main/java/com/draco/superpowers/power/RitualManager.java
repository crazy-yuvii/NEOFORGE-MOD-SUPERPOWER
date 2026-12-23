package com.draco.superpowers.power;

import com.draco.superpowers.config.ModConfig;
import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.entity.MeteorCoreEntity;
import com.draco.superpowers.network.ModNetworking;
import com.draco.superpowers.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class RitualManager {
    private static final class ActiveRitual {
        final UUID playerUuid;
        final PowerType power;
        final UUID coreEntityUuid; // null if from Orb item
        final Vec3 originPos;
        final int totalTicks;
        int ticksElapsed;

        ActiveRitual(UUID playerUuid, PowerType power, UUID coreEntityUuid, Vec3 originPos, int totalTicks) {
            this.playerUuid = playerUuid;
            this.power = power;
            this.coreEntityUuid = coreEntityUuid;
            this.originPos = originPos;
            this.totalTicks = totalTicks;
        }
    }

    private static final Map<UUID, ActiveRitual> ACTIVE = new HashMap<>();

    public static boolean isInRitual(ServerPlayer player) {
        return ACTIVE.containsKey(player.getUUID());
    }

    public static void startOrbRitual(ServerPlayer player, PowerType power, ItemStack displayStack, int durationTicks) {
        if (!(player.level() instanceof ServerLevel sl)) return;
        ACTIVE.put(player.getUUID(), new ActiveRitual(player.getUUID(), power, null, player.position(), durationTicks));
        ModNetworking.broadcastAnim(player, AnimationType.AWAKENING_CHARGE, 0);
        sl.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.3f, 0.75f);
    }

    public static void startCoreRitual(ServerPlayer player, MeteorCoreEntity core) {
        if (!(player.level() instanceof ServerLevel sl)) return;
        int ticks = Math.max(60, ModConfig.INSTANCE.ritualSeconds * 20);
        ACTIVE.put(player.getUUID(), new ActiveRitual(player.getUUID(), core.getPower(), core.getUUID(), player.position(), ticks));
        ModNetworking.broadcastAnim(player, AnimationType.AWAKENING_CHARGE, 0);
        sl.playSound(null, core.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.5f, 0.7f);
        sl.getServer().getPlayerList().broadcastSystemMessage(
            Component.literal("⚡ " + player.getGameProfile().getName() + " is absorbing the ")
                .withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(core.getPower().displayName() + " Meteor Core!").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)),
            false
        );
    }

    public static void tickServer(MinecraftServer server) {
        var it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            ActiveRitual ritual = it.next().getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(ritual.playerUuid);
            if (player == null || !player.isAlive() || !(player.level() instanceof ServerLevel sl)) {
                resetCoreProgress(server, ritual.coreEntityUuid);
                it.remove();
                continue;
            }

            MeteorCoreEntity core = null;
            if (ritual.coreEntityUuid != null) {
                Entity e = sl.getEntity(ritual.coreEntityUuid);
                if (e instanceof MeteorCoreEntity mc && mc.isAlive()) {
                    core = mc;
                    if (player.distanceToSqr(core) > 8.0 * 8.0) {
                        core.setAbsorbProgress(0f);
                        ModNetworking.broadcastAnim(player, AnimationType.NONE, 0);
                        player.displayClientMessage(Component.literal("Absorption interrupted — moved too far from Core!").withStyle(ChatFormatting.RED), true);
                        it.remove();
                        continue;
                    }
                } else {
                    ModNetworking.broadcastAnim(player, AnimationType.NONE, 0);
                    it.remove();
                    continue;
                }
            }

            ritual.ticksElapsed++;
            float progress = Math.min(1.0f, ritual.ticksElapsed / (float) ritual.totalTicks);
            if (core != null) core.setAbsorbProgress(progress);

            // Smooth levitation during ritual
            double targetY = ritual.originPos.y + 0.35 + Math.sin(progress * Math.PI * 0.7) * 1.4;
            double dy = (targetY - player.getY()) * 0.25;
            player.setDeltaMovement(0.0, dy, 0.0);
            player.hurtMarked = true;
            player.fallDistance = 0.0f;

            // Spiral energy beams
            var dust = ritual.power.dust(1.5f);
            double radius = (1.0 - progress) * 2.5 + 0.25;
            for (int arm = 0; arm < 3; arm++) {
                double a = ritual.ticksElapsed * 0.32 + arm * (Math.PI * 2.0 / 3.0);
                sl.sendParticles(dust,
                    player.getX() + Math.cos(a) * radius,
                    player.getY() + 0.4 + progress * 1.5,
                    player.getZ() + Math.sin(a) * radius,
                    1, 0, 0, 0, 0);
            }

            if (core != null) {
                // Draw tether particles from core to player chest
                Vec3 from = core.position().add(0, 1.0, 0);
                Vec3 to = player.position().add(0, 1.2, 0);
                for (int i = 1; i <= 6; i++) {
                    Vec3 pt = from.lerp(to, i / 7.0);
                    sl.sendParticles(dust, pt.x, pt.y, pt.z, 1, 0.05, 0.05, 0.05, 0);
                }

                // Actionbar progress meter
                int pct = Math.round(progress * 100);
                player.displayClientMessage(
                    Component.literal("✦ Absorbing " + ritual.power.displayName() + " Core: " + pct + "%")
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    true
                );

                // Periodic knockback defense pulse every 2 seconds during Meteor capture
                if (ritual.ticksElapsed % 40 == 0) {
                    AABB box = player.getBoundingBox().inflate(5.5);
                    for (LivingEntity rival : sl.getEntitiesOfClass(LivingEntity.class, box, en -> en != player)) {
                        Vec3 push = rival.position().subtract(player.position()).normalize().scale(0.95);
                        rival.push(push.x, 0.35, push.z);
                        rival.hurtMarked = true;
                    }
                    sl.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 0.8f + progress);
                }
            } else if (ritual.ticksElapsed % 8 == 0) {
                sl.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_CLUSTER_STEP, SoundSource.PLAYERS, 0.9f, 0.7f + progress * 1.2f);
            }

            if (ritual.ticksElapsed >= ritual.totalTicks) {
                completeRitual(player, sl, ritual, core);
                it.remove();
            }
        }
    }

    private static void completeRitual(ServerPlayer player, ServerLevel sl, ActiveRitual ritual, MeteorCoreEntity core) {
        PlayerPowerData oldData = ModAttachments.get(player);
        PlayerPowerData newData = oldData.withAddedTier(ritual.power, ModConfig.INSTANCE.maxPowerTier);
        ModAttachments.set(player, newData);
        int newTier = newData.getTier(ritual.power);

        if (core != null) core.discard();

        ModNetworking.broadcastAnim(player, AnimationType.AWAKENING_BURST, 24);

        AABB box = player.getBoundingBox().inflate(7.5);
        for (LivingEntity nearby : sl.getEntitiesOfClass(LivingEntity.class, box, e -> e != player)) {
            Vec3 push = nearby.position().subtract(player.position()).normalize().scale(1.5);
            nearby.push(push.x, 0.55, push.z);
            nearby.hurtMarked = true;
        }

        var dust = ritual.power.dust(2.2f);
        for (int i = 0; i < 36; i++) {
            double a = (i / 36.0) * Math.PI * 2.0;
            sl.sendParticles(dust, player.getX() + Math.cos(a) * 3.2, player.getY() + 1.0,
                player.getZ() + Math.sin(a) * 3.2, 2, 0.1, 0.1, 0.1, 0.06);
        }
        for (int y = 0; y < 28; y++) {
            sl.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + y * 0.7, player.getZ(), 2, 0.15, 0.1, 0.15, 0.01);
        }

        sl.playSound(null, player.blockPosition(), ModSounds.AWAKENING_BURST.get(), SoundSource.PLAYERS, 1.5f, 1.0f);
        sl.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 1.1f);

        String tierLabel = newTier >= 3 ? "AWAKENED (Tier 3)" : "Tier " + newTier;
        player.sendSystemMessage(
            Component.literal("✦ POWER AWAKENED: ")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal(ritual.power.displayName() + " — " + tierLabel).withStyle(ChatFormatting.AQUA))
        );
    }

    private static void resetCoreProgress(MinecraftServer server, UUID coreUuid) {
        if (coreUuid == null) return;
        for (ServerLevel sl : server.getAllLevels()) {
            Entity e = sl.getEntity(coreUuid);
            if (e instanceof MeteorCoreEntity mc) {
                mc.setAbsorbProgress(0f);
                return;
            }
        }
    }
}
