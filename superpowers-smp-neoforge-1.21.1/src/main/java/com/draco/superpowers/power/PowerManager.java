package com.draco.superpowers.power;

import com.draco.superpowers.SuperpowersMod;
import com.draco.superpowers.config.ModConfig;
import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.network.MindReadPayload;
import com.draco.superpowers.network.ModNetworking;
import com.draco.superpowers.network.PowerActionPayload;
import com.draco.superpowers.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PowerManager {
    private static final ResourceLocation SPEED_MOD_ID = SuperpowersMod.id("hyper_speed");
    private static final ResourceLocation STEP_MOD_ID = SuperpowersMod.id("speed_step");
    private static final ResourceLocation STRENGTH_DMG_ID = SuperpowersMod.id("titan_damage");
    private static final ResourceLocation STRENGTH_KB_ID = SuperpowersMod.id("titan_kb_res");

    private static final Map<UUID, Map<PowerType, Long>> PRIMARY_CDS = new HashMap<>();
    private static final Map<UUID, Map<PowerType, Long>> SECONDARY_CDS = new HashMap<>();
    private static final Map<UUID, UUID> TK_HELD = new HashMap<>();
    private static final Map<UUID, ControlledTarget> MIND_CONTROLLED = new HashMap<>();
    private static final Map<UUID, Integer> SLAM_PENDING = new HashMap<>();
    private static final Map<UUID, Integer> FALL_IMMUNITY = new HashMap<>();
    private static final Map<UUID, Boolean> HIGH_AIRBORNE = new HashMap<>();
    private static final Map<UUID, Boolean> SPIN_HOLDING = new HashMap<>();

    private static final class ControlledTarget {
        final UUID targetUuid;
        int ticksLeft;

        ControlledTarget(UUID targetUuid, int ticksLeft) {
            this.targetUuid = targetUuid;
            this.ticksLeft = ticksLeft;
        }
    }

    public static boolean isMindControlledBy(LivingEntity victim, ServerPlayer attacker) {
        ControlledTarget ct = MIND_CONTROLLED.get(attacker.getUUID());
        return ct != null && ct.targetUuid.equals(victim.getUUID()) && ct.ticksLeft > 0;
    }

    public static boolean isPlayerControlled(UUID victimUuid) {
        for (ControlledTarget ct : MIND_CONTROLLED.values()) {
            if (ct.targetUuid.equals(victimUuid) && ct.ticksLeft > 0) return true;
        }
        return false;
    }

    public static boolean hasFallImmunity(ServerPlayer player) {
        PlayerPowerData d = ModAttachments.get(player);
        return FALL_IMMUNITY.containsKey(player.getUUID())
            || d.hasPower(PowerType.FLIGHT)
            || d.hasPower(PowerType.SPEED);
    }

    public static int[] getActiveCooldownInfo(ServerPlayer player, PlayerPowerData data) {
        PowerType active = data.activePower();
        if (active == null) return new int[]{0, 0, 0, 0};
        long now = player.level().getGameTime();
        int tier = data.getTier(active);

        long pReady = PRIMARY_CDS.getOrDefault(player.getUUID(), Map.of()).getOrDefault(active, 0L);
        long sReady = SECONDARY_CDS.getOrDefault(player.getUUID(), Map.of()).getOrDefault(active, 0L);

        int pLeft = (int) Math.max(0, pReady - now);
        int sLeft = (int) Math.max(0, sReady - now);
        return new int[]{pLeft, active.primaryCooldown(tier), sLeft, active.secondaryCooldown(tier)};
    }

    public static void handleAction(ServerPlayer player, int actionId) {
        if (RitualManager.isInRitual(player)) return;

        PlayerPowerData data = ModAttachments.get(player);
        if (data.totalPowerCount() == 0) return;

        if (actionId == PowerActionPayload.SWAP_POWER) {
            List<PowerType> unlocked = data.unlockedOrdered();
            if (unlocked.size() <= 1) return;
            SPIN_HOLDING.remove(player.getUUID());
            PowerType cur = data.activePower();
            int idx = unlocked.indexOf(cur);
            PowerType next = unlocked.get((idx + 1) % unlocked.size());
            ModAttachments.set(player, data.withStates(
                data.flightActive(), data.speedAuraActive(), data.strengthAuraActive(),
                data.invisibilityActive(), data.mindReadActive(), data.flameAuraActive(),
                0, data.flightBoostTicks(), data.phasingTicks(), data.suppressedTicks(), data.energy()
            ).withActivePower(next));
            player.level().playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.45f, 1.5f);
            return;
        }

        if (data.isSuppressed()) {
            player.displayClientMessage(
                Component.literal("Powers SUPPRESSED (" + (data.suppressedTicks() / 20 + 1) + "s)").withStyle(ChatFormatting.RED),
                true
            );
            return;
        }

        PowerType active = data.activePower();
        if (active == null) return;
        int tier = data.getTier(active);

        if (actionId == PowerActionPayload.PRIMARY_HOLD_START) {
            if (active == PowerType.FLIGHT) {
                SPIN_HOLDING.put(player.getUUID(), true);
                ModAttachments.set(player, data.withStates(
                    data.flightActive(), data.speedAuraActive(), data.strengthAuraActive(),
                    data.invisibilityActive(), data.mindReadActive(), data.flameAuraActive(),
                    Math.max(1, data.spinChargeTicks()), data.flightBoostTicks(),
                    data.phasingTicks(), data.suppressedTicks(), data.energy()
                ));
                ModNetworking.broadcastAnim(player, AnimationType.SPIN_CHARGE, 0);
            } else {
                triggerPrimary(player, data, active, tier);
            }
            return;
        }

        if (actionId == PowerActionPayload.PRIMARY_HOLD_RELEASE) {
            if (active == PowerType.FLIGHT && SPIN_HOLDING.remove(player.getUUID()) != null) {
                releaseFlightSpin(player, data, tier);
            }
            return;
        }

        if (actionId == PowerActionPayload.PRIMARY_TAP) {
            triggerPrimary(player, data, active, tier);
        } else if (actionId == PowerActionPayload.SECONDARY_TAP) {
            triggerSecondary(player, data, active, tier);
        }
    }

    private static void releaseFlightSpin(ServerPlayer player, PlayerPowerData data, int tier) {
        int spinTicks = data.spinChargeTicks();
        if (spinTicks < 8) {
            // Short tap toggles free superhero flight cleanly
            boolean enable = !data.flightActive();
            ModAttachments.set(player, data.withStates(
                enable, data.speedAuraActive(), data.strengthAuraActive(),
                data.invisibilityActive(), data.mindReadActive(), data.flameAuraActive(),
                0, 0, data.phasingTicks(), data.suppressedTicks(), data.energy()
            ));
            applyFlightAbilities(player, enable, 0.08f + (tier - 1) * 0.02f);
            ModNetworking.broadcastAnim(player, enable ? AnimationType.HOVER_IDLE : AnimationType.NONE, 0);
            player.level().playSound(null, player.blockPosition(),
                enable ? SoundEvents.ELYTRA_FLYING : SoundEvents.BREEZE_LAND, SoundSource.PLAYERS, 0.7f, 1.3f);
            return;
        }

        // Launched from Shaktimaan Spin-Up -> transitions into Iron Man Horizontal Flight!
        float charge = Math.min(1.0f, spinTicks / (float) PlayerPowerData.SPIN_MAX_TICKS);
        boolean maxPower = charge >= 0.96f;
        int boostTicks = maxPower ? (220 + (tier - 1) * 60) : (int) (80 + charge * 100);

        ModAttachments.set(player, data.withStates(
            true, data.speedAuraActive(), data.strengthAuraActive(),
            data.invisibilityActive(), data.mindReadActive(), data.flameAuraActive(),
            0, boostTicks, data.phasingTicks(), data.suppressedTicks(), data.energy()
        ));

        float flySpeed = 0.09f + charge * (0.11f + (tier - 1) * 0.025f);
        applyFlightAbilities(player, true, flySpeed);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();

        Vec3 look = player.getLookAngle().normalize();
        double launchForce = 1.2 + charge * (2.3 + (tier - 1) * 0.45);
        player.setDeltaMovement(look.x * launchForce, Math.max(0.45, look.y * launchForce + 0.35), look.z * launchForce);
        player.hurtMarked = true;

        ModNetworking.broadcastAnim(player, AnimationType.IRON_MAN_FLY, 0);

        if (player.level() instanceof ServerLevel sl) {
            if (maxPower) {
                sl.sendParticles(ParticleTypes.SONIC_BOOM, player.getX(), player.getY() + 1.0, player.getZ(), 2, 0.2, 0.2, 0.2, 0);
                sl.sendParticles(PowerType.FLIGHT.dust(2.2f), player.getX(), player.getY() + 0.8, player.getZ(), 32, 1.4, 0.8, 1.4, 0.12);
                sl.playSound(null, player.blockPosition(), ModSounds.FLIGHT_SONIC_BOOM.get(), SoundSource.PLAYERS, 1.6f, 1.0f);
                // Knockback nearby enemies from the supersonic takeoff shockwave
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(5.5), en -> en != player)) {
                    Vec3 away = e.position().subtract(player.position()).normalize().scale(1.4);
                    e.push(away.x, 0.55, away.z);
                    e.hurtMarked = true;
                }
            } else {
                sl.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.5, player.getZ(), 18, 0.6, 0.4, 0.6, 0.12);
                sl.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.1f, 1.1f + charge * 0.4f);
            }
        }
    }

    private static void triggerPrimary(ServerPlayer player, PlayerPowerData data, PowerType power, int tier) {
        switch (power) {
            case FLIGHT -> {
                boolean enable = !data.flightActive();
                ModAttachments.set(player, data.withStates(
                    enable, data.speedAuraActive(), data.strengthAuraActive(),
                    data.invisibilityActive(), data.mindReadActive(), data.flameAuraActive(),
                    0, 0, data.phasingTicks(), data.suppressedTicks(), data.energy()
                ));
                applyFlightAbilities(player, enable, 0.08f + (tier - 1) * 0.02f);
                ModNetworking.broadcastAnim(player, enable ? AnimationType.HOVER_IDLE : AnimationType.NONE, 0);
            }
            case SPEED -> {
                // Free unlimited toggle
                boolean enable = !data.speedAuraActive();
                ModAttachments.set(player, data.withStates(
                    data.flightActive(), enable, data.strengthAuraActive(),
                    data.invisibilityActive(), data.mindReadActive(), data.flameAuraActive(),
                    data.spinChargeTicks(), data.flightBoostTicks(), data.phasingTicks(), data.suppressedTicks(), data.energy()
                ));
                player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7f, enable ? 1.6f : 0.7f);
            }
            case STRENGTH -> {
                // Free unlimited toggle
                boolean enable = !data.strengthAuraActive();
                ModAttachments.set(player, data.withStates(
                    data.flightActive(), data.speedAuraActive(), enable,
                    data.invisibilityActive(), data.mindReadActive(), data.flameAuraActive(),
                    data.spinChargeTicks(), data.flightBoostTicks(), data.phasingTicks(), data.suppressedTicks(), data.energy()
                ));
                player.level().playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5f, enable ? 1.4f : 0.65f);
            }
            case ELEMENTAL -> {
                if (player.isShiftKeyDown()) {
                    // Inferno Nova 360 blast
                    if (!consumeAbility(player, data, power, tier, false)) return;
                    ModNetworking.broadcastAnim(player, AnimationType.INFERNO_NOVA, 20);
                    if (player.level() instanceof ServerLevel sl) {
                        double radius = 7.0 + (tier - 1) * 2.0;
                        float dmg = 10.0f + (tier - 1) * 4.0f;
                        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius), e -> e != player)) {
                            target.hurt(sl.damageSources().inFire(), dmg);
                            target.igniteForSeconds(6.0f);
                            Vec3 away = target.position().subtract(player.position()).normalize().scale(1.6);
                            target.push(away.x, 0.55, away.z);
                            target.hurtMarked = true;
                        }
                        sl.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 1.0, player.getZ(), 70, 2.5, 0.8, 2.5, 0.2);
                        sl.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.3f, 0.8f);
                    }
                    return;
                }
                if (!consumeAbility(player, data, power, tier, true)) return;
                ModNetworking.broadcastAnim(player, AnimationType.FIRE_BLAST, 12);
                if (player.level() instanceof ServerLevel sl) {
                    Vec3 look = player.getLookAngle().normalize();
                    int blastPower = ModConfig.INSTANCE.allowBlockGriefing ? (2 + tier) : 0;
                    LargeFireball fb = new LargeFireball(sl, player, look.scale(2.1 + tier * 0.35), blastPower);
                    fb.setPos(player.getX() + look.x * 1.5, player.getEyeY() - 0.15, player.getZ() + look.z * 1.5);
                    sl.addFreshEntity(fb);
                    sl.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.1f, 0.85f);
                }
            }
            case PHASING -> {
                // Free unlimited True Invisibility toggle
                boolean enable = !data.invisibilityActive();
                ModAttachments.set(player, data.withStates(
                    data.flightActive(), data.speedAuraActive(), data.strengthAuraActive(),
                    enable, data.mindReadActive(), data.flameAuraActive(),
                    data.spinChargeTicks(), data.flightBoostTicks(), data.phasingTicks(), data.suppressedTicks(), data.energy()
                ));
                ModNetworking.broadcastAnim(player, AnimationType.STEALTH_SWIPE, 12);
                if (player.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.4, 0.7, 0.4, 0.04);
                }
                player.level().playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.65f, enable ? 1.5f : 0.75f);
            }
            case JEAN_GREY -> {
                // Free unlimited Mind Reading toggle!
                boolean enable = !data.mindReadActive();
                ModAttachments.set(player, data.withStates(
                    data.flightActive(), data.speedAuraActive(), data.strengthAuraActive(),
                    data.invisibilityActive(), enable, data.flameAuraActive(),
                    data.spinChargeTicks(), data.flightBoostTicks(), data.phasingTicks(), data.suppressedTicks(), data.energy()
                ));
                ModNetworking.broadcastAnim(player, enable ? AnimationType.MIND_READ : AnimationType.NONE, 0);
                if (!enable) {
                    ModNetworking.sendMindRead(player, MindReadPayload.EMPTY);
                } else {
                    player.level().playSound(null, player.blockPosition(), ModSounds.PSYCHIC_HUM.get(), SoundSource.PLAYERS, 0.8f, 1.1f);
                }
            }
        }
    }

    private static void triggerSecondary(ServerPlayer player, PlayerPowerData data, PowerType power, int tier) {
        switch (power) {
            case FLIGHT -> {
                if (!consumeAbility(player, data, power, tier, false)) return;
                Vec3 look = player.getLookAngle().normalize();
                double speed = 2.6 + (tier - 1) * 0.65;
                player.setDeltaMovement(look.scale(speed));
                player.hurtMarked = true;
                FALL_IMMUNITY.put(player.getUUID(), 80);
                ModNetworking.broadcastAnim(player, AnimationType.IRON_MAN_FLY, 0);
                if (player.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.SONIC_BOOM, player.getX(), player.getY() + 1.0, player.getZ(), 2, 0.2, 0.2, 0.2, 0);
                    sl.playSound(null, player.blockPosition(), ModSounds.FLIGHT_SONIC_BOOM.get(), SoundSource.PLAYERS, 1.5f, 1.15f);
                    for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(5.0), en -> en != player)) {
                        e.hurt(sl.damageSources().sonicBoom(player), 9.0f + (tier - 1) * 3.5f);
                        Vec3 away = e.position().subtract(player.position()).normalize().scale(1.8);
                        e.push(away.x, 0.6, away.z);
                        e.hurtMarked = true;
                    }
                }
            }
            case SPEED -> {
                // Time-Blur Blitz: High-speed lightning dash + multi-strike everything in path!
                if (!consumeAbility(player, data, power, tier, false)) return;
                ModNetworking.broadcastAnim(player, AnimationType.TIME_BLUR_BLITZ, 18);
                Vec3 look = player.getLookAngle().normalize();
                double dashDist = 11.0 + (tier - 1) * 4.0;
                player.setDeltaMovement(look.x * 2.8, Math.max(0.2, look.y * 1.4), look.z * 2.8);
                player.hurtMarked = true;
                FALL_IMMUNITY.put(player.getUUID(), 60);

                if (player.level() instanceof ServerLevel sl) {
                    Vec3 start = player.position().add(0, 1.0, 0);
                    Vec3 end = start.add(look.scale(dashDist));
                    AABB sweep = new AABB(start, end).inflate(2.8);
                    float dmg = 10.0f + (tier - 1) * 4.0f;
                    boolean blazeCombo = data.hasPower(PowerType.ELEMENTAL);
                    for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, sweep, e -> e != player)) {
                        target.hurt(sl.damageSources().playerAttack(player), dmg);
                        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2));
                        if (blazeCombo) target.igniteForSeconds(5.0f);
                        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + 1.0, target.getZ(), 14, 0.4, 0.5, 0.4, 0.15);
                    }
                    for (int i = 0; i <= 12; i++) {
                        Vec3 pt = start.lerp(end, i / 12.0);
                        sl.sendParticles(PowerType.SPEED.dust(1.5f), pt.x, pt.y, pt.z, 3, 0.25, 0.25, 0.25, 0.05);
                    }
                    sl.playSound(null, player.blockPosition(), ModSounds.SPEED_BLITZ.get(), SoundSource.PLAYERS, 1.3f, 1.05f);
                }
            }
            case STRENGTH -> {
                // Titan Crater Slam!
                if (!consumeAbility(player, data, power, tier, false)) return;
                ModNetworking.broadcastAnim(player, AnimationType.SLAM_LEAP, 26);
                Vec3 look = player.getLookAngle();
                player.setDeltaMovement(look.x * 0.9, 1.15 + (tier - 1) * 0.25, look.z * 0.9);
                player.hurtMarked = true;
                SLAM_PENDING.put(player.getUUID(), 90);
                FALL_IMMUNITY.put(player.getUUID(), 120);
                player.level().playSound(null, player.blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 1.2f, 0.7f);
            }
            case ELEMENTAL -> {
                // Storm Call: Multiple simultaneous lightning strikes!
                if (!consumeAbility(player, data, power, tier, false)) return;
                if (!(player.level() instanceof ServerLevel sl)) return;
                ModNetworking.broadcastAnim(player, AnimationType.STORM_CALL, 20);
                double range = 48.0 + (tier - 1) * 14.0;
                Vec3 center = raycastPoint(player, range);
                int bolts = 2 + tier; // 3, 4, or 5 bolts!
                for (int i = 0; i < bolts; i++) {
                    double ox = (i == 0) ? 0.0 : (Math.cos(i * 2.1) * 2.2);
                    double oz = (i == 0) ? 0.0 : (Math.sin(i * 2.1) * 2.2);
                    spawnLightning(sl, center.add(ox, 0, oz), player);
                }
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(5.0), en -> en != player)) {
                    e.hurt(sl.damageSources().lightningBolt(), 10.0f + (tier - 1) * 4.0f);
                }
            }
            case PHASING -> {
                // Phase Shift through solid walls
                if (!consumeAbility(player, data, power, tier, false)) return;
                int ticks = 80 + (tier - 1) * 35;
                PlayerPowerData refreshed = ModAttachments.get(player);
                ModAttachments.set(player, refreshed.withStates(
                    refreshed.flightActive(), refreshed.speedAuraActive(), refreshed.strengthAuraActive(),
                    refreshed.invisibilityActive(), refreshed.mindReadActive(), refreshed.flameAuraActive(),
                    refreshed.spinChargeTicks(), refreshed.flightBoostTicks(), ticks, refreshed.suppressedTicks(), refreshed.energy()
                ));
                ModNetworking.broadcastAnim(player, AnimationType.PHASE_GLIDE, 0);
                player.level().playSound(null, player.blockPosition(), ModSounds.PHASE_SHIFT.get(), SoundSource.PLAYERS, 1.1f, 1.0f);
            }
            case JEAN_GREY -> {
                if (player.isShiftKeyDown() || TK_HELD.containsKey(player.getUUID())) {
                    handleTelekinesis(player, data, tier);
                    return;
                }
                // Mind Control!
                if (!consumeAbility(player, data, power, tier, false)) return;
                if (!(player.level() instanceof ServerLevel sl)) return;
                Entity target = raycastEntity(player, 34.0 + (tier - 1) * 8.0);
                if (!(target instanceof LivingEntity living)) {
                    player.displayClientMessage(Component.literal("Look at a mob or player to Mind Control!").withStyle(ChatFormatting.LIGHT_PURPLE), true);
                    return;
                }

                ModNetworking.broadcastAnim(player, AnimationType.MIND_CONTROL, 26);
                sl.playSound(null, player.blockPosition(), ModSounds.MIND_CONTROL.get(), SoundSource.PLAYERS, 1.3f, 1.0f);

                if (living instanceof Mob mob) {
                    int dur = 240 + (tier - 1) * 80;
                    MIND_CONTROLLED.put(player.getUUID(), new ControlledTarget(mob.getUUID(), dur));
                    mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, dur, 0, false, false));
                    mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, dur, 1, false, false));
                    mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, 1, false, false));
                    redirectMobTarget(sl, mob, player);
                    player.displayClientMessage(
                        Component.literal("✦ Mind Controlling " + mob.getDisplayName().getString() + "!").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
                        true
                    );
                } else if (living instanceof ServerPlayer victim) {
                    int dur = 90 + (tier - 1) * 25;
                    MIND_CONTROLLED.put(player.getUUID(), new ControlledTarget(victim.getUUID(), dur));
                    victim.addEffect(new MobEffectInstance(MobEffects.CONFUSION, dur, 0, false, false));
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dur, 2, false, false));
                    victim.displayClientMessage(
                        Component.literal("✦ Your mind is being CONTROLLED by " + player.getGameProfile().getName() + "!")
                            .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
                        true
                    );
                    player.displayClientMessage(
                        Component.literal("✦ Psychic Puppet Lock on " + victim.getGameProfile().getName() + "!")
                            .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
                        true
                    );
                }
            }
        }
    }

    private static void handleTelekinesis(ServerPlayer player, PlayerPowerData data, int tier) {
        if (!(player.level() instanceof ServerLevel sl)) return;
        UUID heldId = TK_HELD.remove(player.getUUID());
        if (heldId != null) {
            Entity held = sl.getEntity(heldId);
            ModNetworking.broadcastAnim(player, AnimationType.TK_THROW, 14);
            if (held != null) {
                double launch = 2.6 + (tier - 1) * 0.7;
                Vec3 dir = player.getLookAngle().normalize().scale(launch);
                held.setDeltaMovement(dir.x, dir.y + 0.4, dir.z);
                held.hurtMarked = true;
                if (data.hasPower(PowerType.ELEMENTAL)) {
                    spawnLightning(sl, held.position(), player);
                }
                sl.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.85f, 1.55f);
            }
            return;
        }
        if (!consumeAbility(player, data, PowerType.JEAN_GREY, tier, false)) return;
        Entity target = raycastEntity(player, 22.0 + (tier - 1) * 6.0);
        if (target != null) {
            TK_HELD.put(player.getUUID(), target.getUUID());
            ModNetworking.broadcastAnim(player, AnimationType.TK_GRAB, 0);
            sl.playSound(null, player.blockPosition(), ModSounds.PSYCHIC_HUM.get(), SoundSource.PLAYERS, 1.1f, 1.25f);
        }
    }

    public static void tickServer(MinecraftServer server) {
        long gameTime = server.overworld().getGameTime();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(player, gameTime);
        }
    }

    private static void tickPlayer(ServerPlayer player, long gameTime) {
        PlayerPowerData data = ModAttachments.get(player);
        UUID uuid = player.getUUID();

        FALL_IMMUNITY.computeIfPresent(uuid, (k, v) -> v > 1 ? v - 1 : null);
        if (hasFallImmunity(player)) {
            player.fallDistance = 0.0f;
        }

        // 1. Track Shaktimaan 3-second Spin-Up charging
        int nextSpin = data.spinChargeTicks();
        if (Boolean.TRUE.equals(SPIN_HOLDING.get(uuid)) && !data.isSuppressed() && data.activePower() == PowerType.FLIGHT) {
            nextSpin = Math.min(PlayerPowerData.SPIN_MAX_TICKS, nextSpin + 1);
            // Slight cyclone hover & swirling wind particles
            Vec3 vel = player.getDeltaMovement();
            player.setDeltaMovement(vel.x * 0.75, Math.max(0.02, vel.y * 0.5), vel.z * 0.75);
            player.hurtMarked = true;
            if (player.level() instanceof ServerLevel sl) {
                float prog = nextSpin / (float) PlayerPowerData.SPIN_MAX_TICKS;
                double radius = 1.6 - prog * 0.7;
                for (int arm = 0; arm < 2; arm++) {
                    double a = gameTime * (0.4 + prog * 1.1) + arm * Math.PI;
                    sl.sendParticles(PowerType.FLIGHT.dust(1.1f + prog * 0.8f),
                        player.getX() + Math.cos(a) * radius,
                        player.getY() + 0.2 + ((gameTime % 15) / 15.0) * 1.8,
                        player.getZ() + Math.sin(a) * radius,
                        1, 0, 0.06, 0, 0);
                }
                if (nextSpin == PlayerPowerData.SPIN_MAX_TICKS && data.spinChargeTicks() < PlayerPowerData.SPIN_MAX_TICKS) {
                    sl.sendParticles(ParticleTypes.SONIC_BOOM, player.getX(), player.getY() + 1.0, player.getZ(), 1, 0, 0, 0, 0);
                    sl.playSound(null, player.blockPosition(), ModSounds.FLIGHT_SONIC_BOOM.get(), SoundSource.PLAYERS, 1.2f, 1.3f);
                    player.displayClientMessage(Component.literal("⚡ FULL POWER REACHED — RELEASE TO LAUNCH!").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), true);
                }
            }
        } else if (nextSpin > 0) {
            nextSpin = 0;
        }

        // 2. Iron Man Flight Boost Decay & Thruster Trails
        int nextBoost = Math.max(0, data.flightBoostTicks() - 1);
        if (data.flightActive() && !data.isSuppressed() && data.hasPower(PowerType.FLIGHT)) {
            int fTier = data.getTier(PowerType.FLIGHT);
            float targetFlySpeed = (nextBoost > 0)
                ? (0.18f + (fTier - 1) * 0.03f)
                : (0.09f + (fTier - 1) * 0.02f);
            applyFlightAbilities(player, true, targetFlySpeed);

            if (player.getAbilities().flying && player.level() instanceof ServerLevel sl) {
                HIGH_AIRBORNE.put(uuid, true);
                if (gameTime % 2 == 0) {
                    Vec3 back = player.getLookAngle().scale(-0.55);
                    sl.sendParticles(nextBoost > 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.CLOUD,
                        player.getX() + back.x, player.getY() + 0.4, player.getZ() + back.z,
                        nextBoost > 0 ? 3 : 1, 0.15, 0.1, 0.15, 0.02);
                }
            }
        } else if (!player.isCreative() && !player.isSpectator() && player.getAbilities().mayfly) {
            applyFlightAbilities(player, false, 0.05f);
        }

        // 3. Hero Landing detection (3-point superhero landing!)
        if (!player.onGround() && player.getDeltaMovement().y < -0.58) {
            HIGH_AIRBORNE.put(uuid, true);
        } else if (player.onGround() && Boolean.TRUE.equals(HIGH_AIRBORNE.remove(uuid))) {
            if (data.hasPower(PowerType.FLIGHT) || data.hasPower(PowerType.STRENGTH)) {
                ModNetworking.broadcastAnim(player, AnimationType.HERO_LANDING, 18);
                if (player.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(), 18, 0.8, 0.05, 0.8, 0.08);
                    sl.playSound(null, player.blockPosition(), SoundEvents.BREEZE_LAND, SoundSource.PLAYERS, 1.0f, 0.8f);
                }
            }
        }

        // 4. Titan Crater Slam impact check
        Integer slamTicks = SLAM_PENDING.get(uuid);
        if (slamTicks != null) {
            if (slamTicks < 84 && player.onGround()) {
                performCraterSlam(player, data);
                SLAM_PENDING.remove(uuid);
            } else if (slamTicks <= 1) {
                SLAM_PENDING.remove(uuid);
            } else {
                SLAM_PENDING.put(uuid, slamTicks - 1);
            }
        }

        // 5. Speedster Hyper-Speed, Step-Up & Water Running (FREE)
        boolean speedOn = !data.isSuppressed() && data.speedAuraActive() && data.hasPower(PowerType.SPEED);
        int spTier = data.getTier(PowerType.SPEED);
        updateAttribute(player, Attributes.MOVEMENT_SPEED, SPEED_MOD_ID, speedOn,
            0.55 + (spTier - 1) * 0.30, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        updateAttribute(player, Attributes.STEP_HEIGHT, STEP_MOD_ID, speedOn,
            0.65, AttributeModifier.Operation.ADD_VALUE);

        if (speedOn && player.isSprinting() && !player.isShiftKeyDown()) {
            // Water / Lava Running!
            BlockPos below = BlockPos.containing(player.getX(), player.getY() - 0.15, player.getZ());
            if (!player.isUnderWater() && !player.level().getFluidState(below).isEmpty()) {
                Vec3 vel = player.getDeltaMovement();
                player.setDeltaMovement(vel.x, Math.max(vel.y, 0.03), vel.z);
                player.setOnGround(true);
                player.hurtMarked = true;
            }
            if (gameTime % 2 == 0 && player.level() instanceof ServerLevel sl) {
                sl.sendParticles(PowerType.SPEED.dust(1.1f), player.getX(), player.getY() + 0.5, player.getZ(), 2, 0.2, 0.3, 0.2, 0.02);
            }
        }

        // 6. Titan Strength Attributes (FREE)
        boolean strOn = !data.isSuppressed() && data.strengthAuraActive() && data.hasPower(PowerType.STRENGTH);
        int strTier = data.getTier(PowerType.STRENGTH);
        updateAttribute(player, Attributes.ATTACK_DAMAGE, STRENGTH_DMG_ID, strOn,
            7.0 + (strTier - 1) * 4.5, AttributeModifier.Operation.ADD_VALUE);
        updateAttribute(player, Attributes.KNOCKBACK_RESISTANCE, STRENGTH_KB_ID, strOn,
            0.75, AttributeModifier.Operation.ADD_VALUE);
        if (strOn && gameTime % 20 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 40, 2, false, false, false));
        }

        // 7. Elemental Fire Immunity (FREE)
        if (!data.isSuppressed() && data.hasPower(PowerType.ELEMENTAL) && gameTime % 20 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, false, false, false));
        }

        // 8. Phasing & True Invisibility
        if (!data.isSuppressed() && data.invisibilityActive() && data.hasPower(PowerType.PHASING)) {
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 25, 0, false, false, false));
        }
        int nextPhase = data.phasingTicks();
        if (nextPhase > 0 && !data.isSuppressed()) {
            player.noPhysics = true;
            Vec3 vel = player.getDeltaMovement();
            if (!player.isShiftKeyDown() && vel.y < 0.0) {
                player.setDeltaMovement(vel.x, 0.0, vel.z);
                player.hurtMarked = true;
            }
            nextPhase--;
            if (nextPhase == 0) {
                player.noPhysics = false;
                ejectFromSolidBlocks(player);
                ModNetworking.broadcastAnim(player, AnimationType.NONE, 0);
            }
        } else if (!player.isSpectator()) {
            player.noPhysics = false;
        }

        // 9. Jean Grey Mind Reading (FREE) + Mind Control + Telekinesis
        if (!data.isSuppressed() && data.mindReadActive() && data.hasPower(PowerType.JEAN_GREY)) {
            if (gameTime % 5 == 0 && player.level() instanceof ServerLevel sl) {
                Entity looked = raycastEntity(player, 48.0);
                if (looked instanceof LivingEntity living) {
                    String heldName = living.getMainHandItem().isEmpty()
                        ? "Empty Hand"
                        : living.getMainHandItem().getHoverName().getString();
                    String targetPow = "";
                    if (living instanceof ServerPlayer spTarget) {
                        PowerType tp = ModAttachments.get(spTarget).activePower();
                        if (tp != null) targetPow = tp.displayName() + " T" + ModAttachments.get(spTarget).getTier(tp);
                    }
                    ModNetworking.sendMindRead(player, new MindReadPayload(
                        true,
                        living.getDisplayName().getString(),
                        living.getHealth(),
                        living.getMaxHealth(),
                        living.getArmorValue(),
                        heldName,
                        targetPow
                    ));
                } else {
                    ModNetworking.sendMindRead(player, MindReadPayload.EMPTY);
                }

                // Subtle psychic sense aura around nearby living beings
                for (LivingEntity nearby : sl.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(24.0), e -> e != player)) {
                    sl.sendParticles(player, PowerType.JEAN_GREY.dust(0.9f), true,
                        nearby.getX(), nearby.getY() + nearby.getBbHeight() + 0.35, nearby.getZ(),
                        1, 0.1, 0.1, 0.1, 0);
                }
            }
        }

        ControlledTarget ct = MIND_CONTROLLED.get(uuid);
        if (ct != null && player.level() instanceof ServerLevel sl) {
            Entity victim = sl.getEntity(ct.targetUuid);
            if (data.isSuppressed() || victim == null || !victim.isAlive() || ct.ticksLeft <= 0) {
                MIND_CONTROLLED.remove(uuid);
            } else {
                ct.ticksLeft--;
                if (victim instanceof Mob mob) {
                    if (ct.ticksLeft % 10 == 0) redirectMobTarget(sl, mob, player);
                } else if (victim instanceof ServerPlayer spVictim) {
                    Vec3 focal = player.getEyePosition().add(player.getLookAngle().scale(6.5));
                    Vec3 pull = focal.subtract(spVictim.position()).scale(0.28);
                    spVictim.setDeltaMovement(pull);
                    spVictim.hurtMarked = true;
                    spVictim.fallDistance = 0.0f;
                    if (ct.ticksLeft == 1) {
                        spVictim.hurt(sl.damageSources().magic(), 8.0f);
                    }
                }
                if (gameTime % 2 == 0) {
                    Vec3 from = player.getEyePosition();
                    Vec3 to = victim.position().add(0, victim.getBbHeight() * 0.6, 0);
                    for (int i = 1; i <= 5; i++) {
                        Vec3 pt = from.lerp(to, i / 6.0);
                        sl.sendParticles(PowerType.JEAN_GREY.dust(1.0f), pt.x, pt.y, pt.z, 1, 0.04, 0.04, 0.04, 0);
                    }
                }
            }
        }

        UUID heldId = TK_HELD.get(uuid);
        if (heldId != null && player.level() instanceof ServerLevel sl) {
            Entity held = sl.getEntity(heldId);
            if (data.isSuppressed() || held == null || !held.isAlive() || held.distanceToSqr(player) > 36.0 * 36.0) {
                TK_HELD.remove(uuid);
                ModNetworking.broadcastAnim(player, AnimationType.NONE, 0);
            } else {
                Vec3 holdPos = player.getEyePosition().add(player.getLookAngle().scale(5.0));
                Vec3 pull = holdPos.subtract(held.position()).scale(0.35);
                held.setDeltaMovement(pull);
                held.fallDistance = 0.0f;
                held.hurtMarked = true;
                if (gameTime % 3 == 0) {
                    sl.sendParticles(PowerType.JEAN_GREY.dust(1.2f), held.getX(), held.getY() + held.getBbHeight() * 0.5, held.getZ(), 3, 0.2, 0.2, 0.2, 0.01);
                }
            }
        }

        // 10. Fast smooth energy regeneration (Selective: passive toggles drain ZERO energy!)
        float energy = data.energy();
        if (energy < PlayerPowerData.MAX_ENERGY && !data.isSuppressed()) {
            energy = Math.min(PlayerPowerData.MAX_ENERGY, energy + 0.55f * ModConfig.INSTANCE.energyRegenMultiplier);
        }

        int nextSuppressed = Math.max(0, data.suppressedTicks() - 1);

        boolean spinChanged = nextSpin != data.spinChargeTicks();
        boolean boostChanged = (nextBoost == 0) != (data.flightBoostTicks() == 0);
        boolean stateChanged = nextPhase != data.phasingTicks()
            || nextSuppressed != data.suppressedTicks()
            || (spinChanged && (nextSpin % 2 == 0 || nextSpin == PlayerPowerData.SPIN_MAX_TICKS))
            || boostChanged
            || (gameTime % 4 == 0 && Math.abs(energy - data.energy()) > 0.35f)
            || (gameTime % 10 == 0 && hasActiveCooldown(player, data));

        if (stateChanged) {
            ModAttachments.set(player, data.withStates(
                data.flightActive(), data.speedAuraActive(), data.strengthAuraActive(),
                data.invisibilityActive(), data.mindReadActive(), data.flameAuraActive(),
                nextSpin, nextBoost, nextPhase, nextSuppressed, energy
            ));
        } else if (nextSpin != data.spinChargeTicks() || nextBoost != data.flightBoostTicks() || energy != data.energy()) {
            // Update server attachment silently between sync ticks
            player.setData(ModAttachments.POWER_DATA.get(), data.withStates(
                data.flightActive(), data.speedAuraActive(), data.strengthAuraActive(),
                data.invisibilityActive(), data.mindReadActive(), data.flameAuraActive(),
                nextSpin, nextBoost, nextPhase, nextSuppressed, energy
            ));
        }
    }

    private static boolean hasActiveCooldown(ServerPlayer player, PlayerPowerData data) {
        int[] cds = getActiveCooldownInfo(player, data);
        return cds[0] > 0 || cds[2] > 0;
    }

    private static void performCraterSlam(ServerPlayer player, PlayerPowerData data) {
        if (!(player.level() instanceof ServerLevel sl)) return;
        int tier = Math.max(1, data.getTier(PowerType.STRENGTH));
        boolean meteorCombo = data.hasPower(PowerType.FLIGHT);
        double radius = (meteorCombo ? 9.5 : 6.5) + (tier - 1) * 1.5;
        float damage = (meteorCombo ? 16.0f : 11.0f) + (tier - 1) * 4.5f;

        ModNetworking.broadcastAnim(player, AnimationType.SLAM_IMPACT, 18);

        AABB box = player.getBoundingBox().inflate(radius, 3.5, radius);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, box, e -> e != player)) {
            target.hurt(sl.damageSources().playerAttack(player), damage);
            Vec3 push = target.position().subtract(player.position()).normalize().scale(meteorCombo ? 2.0 : 1.35);
            target.push(push.x, meteorCombo ? 1.0 : 0.65, push.z);
            target.hurtMarked = true;
        }

        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, player.getX(), player.getY() + 0.2, player.getZ(), meteorCombo ? 2 : 1, 0.6, 0.1, 0.6, 0);
        sl.playSound(null, player.blockPosition(), ModSounds.TITAN_SLAM.get(), SoundSource.PLAYERS, 1.5f, 0.9f);

        if (ModConfig.INSTANCE.allowBlockGriefing) {
            sl.explode(player, player.getX(), player.getY(), player.getZ(), meteorCombo ? 3.5f : 2.2f, Level.ExplosionInteraction.TNT);
        }
    }

    private static boolean consumeAbility(ServerPlayer player, PlayerPowerData data, PowerType power, int tier, boolean isPrimary) {
        long now = player.level().getGameTime();
        Map<UUID, Map<PowerType, Long>> table = isPrimary ? PRIMARY_CDS : SECONDARY_CDS;
        Map<PowerType, Long> cdMap = table.computeIfAbsent(player.getUUID(), k -> new EnumMap<>(PowerType.class));
        long readyAt = cdMap.getOrDefault(power, 0L);
        if (now < readyAt) {
            long remSec = (readyAt - now + 19) / 20;
            player.displayClientMessage(Component.literal(power.displayName() + " ready in " + remSec + "s").withStyle(ChatFormatting.GRAY), true);
            return false;
        }

        float cost = (isPrimary ? power.primaryEnergyCost(tier) : power.secondaryEnergyCost(tier)) * ModConfig.INSTANCE.energyCostMultiplier;
        if (data.energy() < cost) {
            player.displayClientMessage(Component.literal("Recharging Energy...").withStyle(ChatFormatting.YELLOW), true);
            return false;
        }

        int cdTicks = isPrimary ? power.primaryCooldown(tier) : power.secondaryCooldown(tier);
        if (cdTicks > 0) {
            cdMap.put(power, now + cdTicks);
        }
        ModAttachments.set(player, data.withEnergy(data.energy() - cost));
        return true;
    }

    private static void redirectMobTarget(ServerLevel sl, Mob mob, ServerPlayer controller) {
        LivingEntity nearest = null;
        double bestDist = 400.0;
        for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(20.0),
            e -> e != mob && e != controller && e.isAlive())) {
            double d = cand.distanceToSqr(mob);
            if (d < bestDist) {
                bestDist = d;
                nearest = cand;
            }
        }
        mob.setTarget(nearest);
    }

    private static void applyFlightAbilities(ServerPlayer player, boolean canFly, float speed) {
        if (player.isCreative() || player.isSpectator()) return;
        boolean dirty = false;
        if (player.getAbilities().mayfly != canFly) {
            player.getAbilities().mayfly = canFly;
            if (!canFly) {
                player.getAbilities().flying = false;
                FALL_IMMUNITY.put(player.getUUID(), 80);
            }
            dirty = true;
        }
        if (Math.abs(player.getAbilities().getFlyingSpeed() - speed) > 0.005f) {
            player.getAbilities().setFlyingSpeed(speed);
            dirty = true;
        }
        if (dirty) player.onUpdateAbilities();
    }

    private static void spawnLightning(ServerLevel sl, Vec3 pos, ServerPlayer cause) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
        if (bolt != null) {
            bolt.setPos(pos.x, pos.y, pos.z);
            bolt.setCause(cause);
            sl.addFreshEntity(bolt);
        }
    }

    private static Entity raycastEntity(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(range));
        AABB searchBox = player.getBoundingBox().expandTowards(look.scale(range)).inflate(1.6);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
            player, eye, end, searchBox,
            e -> !e.isSpectator() && e.isPickable() && e != player,
            range * range
        );
        return hit != null ? hit.getEntity() : null;
    }

    private static Vec3 raycastPoint(ServerPlayer player, double range) {
        Entity hitEntity = raycastEntity(player, range);
        if (hitEntity != null) return hitEntity.position();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        BlockHitResult hit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() != HitResult.Type.MISS ? hit.getLocation() : end;
    }

    private static void updateAttribute(
        ServerPlayer player, Holder<Attribute> attr, ResourceLocation id,
        boolean active, double amount, AttributeModifier.Operation op
    ) {
        AttributeInstance inst = player.getAttribute(attr);
        if (inst == null) return;
        AttributeModifier existing = inst.getModifier(id);
        if (active) {
            if (existing == null || Math.abs(existing.amount() - amount) > 0.001) {
                inst.removeModifier(id);
                inst.addTransientModifier(new AttributeModifier(id, amount, op));
            }
        } else if (existing != null) {
            inst.removeModifier(id);
        }
    }

    private static void ejectFromSolidBlocks(ServerPlayer player) {
        BlockPos pos = player.blockPosition();
        if (!player.level().getBlockState(pos).isAir() || !player.level().getBlockState(pos.above()).isAir()) {
            for (int y = 1; y <= 10; y++) {
                BlockPos check = pos.above(y);
                if (player.level().getBlockState(check).isAir() && player.level().getBlockState(check.above()).isAir()) {
                    player.teleportTo(check.getX() + 0.5, check.getY(), check.getZ() + 0.5);
                    return;
                }
            }
        }
    }
}
