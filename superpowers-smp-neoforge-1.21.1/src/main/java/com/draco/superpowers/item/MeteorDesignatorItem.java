package com.draco.superpowers.item;

import com.draco.superpowers.power.MeteorManager;
import com.draco.superpowers.power.PowerType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class MeteorDesignatorItem extends Item {
    public MeteorDesignatorItem(Properties properties) {
        super(properties);
    }

    private static PowerType getSelectedPower(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        PowerType p = PowerType.byId(tag.getString("SelectedPower"));
        return p != null ? p : PowerType.FLIGHT;
    }

    private static MeteorManager.Difficulty getDifficulty(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return MeteorManager.Difficulty.byName(tag.getString("Difficulty"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) return InteractionResultHolder.consume(stack);
        if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
            return InteractionResultHolder.pass(stack);
        }

        if (sp.isShiftKeyDown()) {
            PowerType[] all = PowerType.values();
            PowerType cur = getSelectedPower(stack);
            PowerType next = all[(cur.ordinal() + 1) % all.length];
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("SelectedPower", next.id()));
            sp.displayClientMessage(
                Component.literal("Meteor Target Core: " + next.displayName()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                true
            );
            sl.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8f, 1.4f);
            return InteractionResultHolder.sidedSuccess(stack, false);
        }

        Vec3 eye = sp.getEyePosition();
        Vec3 end = eye.add(sp.getLookAngle().scale(140.0));
        BlockHitResult hit = sl.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, sp));
        Vec3 target = hit.getType() != HitResult.Type.MISS ? hit.getLocation() : end;

        PowerType chosen = getSelectedPower(stack);
        MeteorManager.Difficulty diff = getDifficulty(stack);
        MeteorManager.spawnMeteor(sl, target, chosen, 4, diff);
        sp.getCooldowns().addCooldown(this, 60);
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        PowerType p = getSelectedPower(stack);
        tooltip.add(Component.literal("Selected Core: " + p.displayName()).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("Right-Click: Call Meteor at Crosshair").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("Sneak + Right-Click: Cycle Power Core").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Use /meteor spawn for exact coordinates & difficulty").withStyle(ChatFormatting.DARK_GRAY));
    }
}
