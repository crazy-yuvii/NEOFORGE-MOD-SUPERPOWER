package com.draco.superpowers.data;

import com.draco.superpowers.SuperpowersMod;
import com.draco.superpowers.network.ModNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, SuperpowersMod.MOD_ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerPowerData>> POWER_DATA =
        ATTACHMENTS.register("power_data", () -> AttachmentType.builder(() -> PlayerPowerData.EMPTY)
            .serialize(PlayerPowerData.CODEC)
            .copyOnDeath()
            .build());

    public static PlayerPowerData get(Player player) {
        return player.getData(POWER_DATA.get());
    }

    public static void set(Player player, PlayerPowerData data) {
        player.setData(POWER_DATA.get(), data);
        if (player instanceof ServerPlayer serverPlayer) {
            ModNetworking.syncPowerData(serverPlayer, data);
        }
    }
}
