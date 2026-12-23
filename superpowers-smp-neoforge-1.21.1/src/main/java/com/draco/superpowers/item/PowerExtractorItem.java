package com.draco.superpowers.item;

import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.power.PowerType;
import com.draco.superpowers.power.RitualManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public final class PowerExtractorItem extends Item {
    public PowerExtractorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) return InteractionResultHolder.consume(stack);
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResultHolder.pass(stack);
        if (RitualManager.isInRitual(serverPlayer)) return InteractionResultHolder.fail(stack);

        PlayerPowerData data = ModAttachments.get(serverPlayer);
        PowerType active = data.activePower();
        if (active == null) {
            serverPlayer.sendSystemMessage(Component.literal("No active power to extract.").withStyle(ChatFormatting.GRAY));
            return InteractionResultHolder.fail(stack);
        }

        ModAttachments.set(serverPlayer, data.withRemovedTier(active));
        if (!serverPlayer.getAbilities().instabuild) {
            stack.shrink(1);
        }

        ItemStack orb = new ItemStack(ModItems.orbFor(active));
        if (!serverPlayer.getInventory().add(orb)) {
            ItemEntity drop = new ItemEntity(level, serverPlayer.getX(), serverPlayer.getY() + 0.5, serverPlayer.getZ(), orb);
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }

        level.playSound(null, serverPlayer.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0f, 1.3f);
        serverPlayer.sendSystemMessage(
            Component.literal("Extracted 1 Tier of " + active.displayName() + " into a Power Core.")
                .withStyle(ChatFormatting.AQUA)
        );
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Extracts 1 Tier of your active power into a Core.").withStyle(ChatFormatting.GRAY));
    }
}
