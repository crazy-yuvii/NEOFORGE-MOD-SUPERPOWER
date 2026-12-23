package com.draco.superpowers.power;

import com.draco.superpowers.config.ModConfig;
import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.item.ModItems;
import com.draco.superpowers.network.ModNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class PowerEventHandlers {
    public static void register(IEventBus bus) {
        bus.addListener(PowerEventHandlers::onLogin);
        bus.addListener(PowerEventHandlers::onRespawn);
        bus.addListener(PowerEventHandlers::onChangeDimension);
        bus.addListener(PowerEventHandlers::onStartTracking);
        bus.addListener(PowerEventHandlers::onLivingDeath);
        bus.addListener(PowerEventHandlers::onIncomingDamage);
        bus.addListener(PowerEventHandlers::onAttackEntity);
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            ModNetworking.syncPowerData(sp, ModAttachments.get(sp));
        }
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            ModNetworking.syncPowerData(sp, ModAttachments.get(sp));
        }
    }

    private static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            ModNetworking.syncPowerData(sp, ModAttachments.get(sp));
        }
    }

    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target) {
            ModNetworking.syncPowerDataTo(viewer, target, ModAttachments.get(target));
        }
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        // Fall immunity for Flight & Speed users
        if (event.getEntity() instanceof ServerPlayer sp) {
            if (event.getSource().is(DamageTypeTags.IS_FALL) && PowerManager.hasFallImmunity(sp)) {
                event.setCanceled(true);
                return;
            }
            PlayerPowerData d = ModAttachments.get(sp);
            if (!d.isSuppressed() && d.hasPower(PowerType.ELEMENTAL) && event.getSource().is(DamageTypeTags.IS_FIRE)) {
                event.setCanceled(true);
                return;
            }
            // Mind-controlled victims cannot hurt their controller
            if (event.getSource().getEntity() instanceof LivingEntity attacker && PowerManager.isMindControlledBy(attacker, sp)) {
                event.setCanceled(true);
            }
        }
    }

    private static void onAttackEntity(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer attacker) || !(event.getTarget() instanceof LivingEntity victim)) {
            return;
        }
        PlayerPowerData data = ModAttachments.get(attacker);
        if (data.isSuppressed()) return;

        // Titan Strength Heavy Haymaker Animation + knockback
        if (data.strengthAuraActive() && data.hasPower(PowerType.STRENGTH)) {
            ModNetworking.broadcastAnim(attacker, AnimationType.TITAN_PUNCH, 12);
            Vec3 kb = attacker.getLookAngle().normalize().scale(1.1);
            victim.push(kb.x, 0.35, kb.z);
            victim.hurtMarked = true;
        }

        // Phantom Ambush: Attacking out of True Invisibility
        if (data.invisibilityActive() && data.hasPower(PowerType.PHASING)) {
            ModAttachments.set(attacker, data.withStates(
                data.flightActive(), data.speedAuraActive(), data.strengthAuraActive(),
                false, data.mindReadActive(), data.flameAuraActive(),
                data.spinChargeTicks(), data.flightBoostTicks(), data.phasingTicks(), data.suppressedTicks(), data.energy()
            ));
            ModNetworking.broadcastAnim(attacker, AnimationType.PHANTOM_AMBUSH, 14);
            if (attacker.level() instanceof ServerLevel sl) {
                float bonus = 8.0f + (data.hasPower(PowerType.STRENGTH) ? 6.0f : 0.0f);
                victim.hurt(sl.damageSources().playerAttack(attacker), bonus);
                Vec3 kb = attacker.getLookAngle().normalize().scale(1.5);
                victim.push(kb.x, 0.48, kb.z);
                victim.hurtMarked = true;
                sl.playSound(null, victim.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.3f, 0.7f);
            }
        }
    }

    private static void onLivingDeath(LivingDeathEvent event) {
        if (!ModConfig.INSTANCE.pvpDropOrbOnDeath) return;
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer killer) || killer == victim) return;

        PlayerPowerData data = ModAttachments.get(victim);
        List<PowerType> unlocked = data.unlockedOrdered();
        if (unlocked.isEmpty()) return;

        PowerType dropped = unlocked.get(ThreadLocalRandom.current().nextInt(unlocked.size()));
        ModAttachments.set(victim, data.withRemovedTier(dropped));

        ItemStack orb = new ItemStack(ModItems.orbFor(dropped));
        if (victim.level() instanceof ServerLevel sl) {
            ItemEntity entity = new ItemEntity(sl, victim.getX(), victim.getY() + 0.5, victim.getZ(), orb);
            entity.setGlowingTag(true);
            entity.setDefaultPickUpDelay();
            sl.addFreshEntity(entity);

            sl.getServer().getPlayerList().broadcastSystemMessage(
                Component.literal("⚡ " + victim.getGameProfile().getName() + " dropped a ")
                    .withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(dropped.displayName() + " Core").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
                    .append(Component.literal(" in battle against " + killer.getGameProfile().getName() + "!").withStyle(ChatFormatting.GOLD)),
                false
            );
        }
    }
}
