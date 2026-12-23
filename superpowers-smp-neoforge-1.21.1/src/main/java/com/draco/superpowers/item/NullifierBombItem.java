package com.draco.superpowers.item;

import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;

public final class NullifierBombItem extends Item {
    public NullifierBombItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) return InteractionResultHolder.consume(stack);
        if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
            return InteractionResultHolder.pass(stack);
        }

        AABB box = sp.getBoundingBox().inflate(9.0);
        int affected = 0;
        for (ServerPlayer target : sl.getEntitiesOfClass(ServerPlayer.class, box, p -> p != sp)) {
            PlayerPowerData td = ModAttachments.get(target);
            if (td.totalPowerCount() > 0) {
                ModAttachments.set(target, td.withStates(
                    false, false, false, false, false, false,
                    0, 0, 0, 240, 0.0f
                ));
                target.sendSystemMessage(
                    Component.literal("⚡ Your superpowers have been SUPPRESSED for 12s!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                );
                affected++;
            }
        }

        sl.sendParticles(ParticleTypes.SONIC_BOOM, sp.getX(), sp.getY() + 1.0, sp.getZ(), 2, 0.4, 0.2, 0.4, 0.0);
        sl.playSound(null, sp.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.0f, 1.3f);
        sp.displayClientMessage(
            Component.literal("Nullifier Pulse hit " + affected + " superpowered player(s)!").withStyle(ChatFormatting.RED),
            true
        );

        if (!sp.getAbilities().instabuild) {
            stack.shrink(1);
        }
        sp.getCooldowns().addCooldown(this, 100);
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Suppresses nearby players' superpowers for 12s.").withStyle(ChatFormatting.RED));
    }
}
