package com.draco.superpowers.item;

import com.draco.superpowers.config.ModConfig;
import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.power.PowerType;
import com.draco.superpowers.power.RitualManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public final class PowerOrbItem extends Item {
    private final PowerType power;

    public PowerOrbItem(PowerType power, Properties properties) {
        super(properties);
        this.power = power;
    }

    public PowerType power() {
        return power;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.consume(stack);
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.pass(stack);
        }
        if (RitualManager.isInRitual(serverPlayer)) {
            return InteractionResultHolder.fail(stack);
        }

        PlayerPowerData data = ModAttachments.get(serverPlayer);
        if (data.getTier(power) >= ModConfig.INSTANCE.maxPowerTier) {
            serverPlayer.sendSystemMessage(
                Component.literal(power.displayName() + " is already at Maximum Tier (" + ModConfig.INSTANCE.maxPowerTier + ").")
                    .withStyle(ChatFormatting.YELLOW)
            );
            return InteractionResultHolder.fail(stack);
        }

        ItemStack copyForDisplay = stack.copyWithCount(1);
        if (!serverPlayer.getAbilities().instabuild) {
            stack.shrink(1);
        }

        RitualManager.startOrbRitual(serverPlayer, power, copyForDisplay, 60);
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Right-click to awaken " + power.displayName()).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("Primary: " + power.primaryLabel()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Heavy: " + power.secondaryLabel()).withStyle(ChatFormatting.GOLD));
    }
}
