package com.draco.superpowers.entity;

import com.draco.superpowers.config.ModConfig;
import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.power.PowerType;
import com.draco.superpowers.power.RitualManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

public final class MeteorCoreEntity extends Entity {
    private static final EntityDataAccessor<String> DATA_POWER_ID =
        SynchedEntityData.defineId(MeteorCoreEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_SHIELDED =
        SynchedEntityData.defineId(MeteorCoreEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_GUARDIANS_LEFT =
        SynchedEntityData.defineId(MeteorCoreEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_ABSORB_PROGRESS =
        SynchedEntityData.defineId(MeteorCoreEntity.class, EntityDataSerializers.FLOAT);

    private final List<UUID> guardianUuids = new ArrayList<>();

    public MeteorCoreEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.setCustomNameVisible(true);
    }

    public void setup(PowerType power, List<UUID> guardians) {
        this.entityData.set(DATA_POWER_ID, power.id());
        this.guardianUuids.clear();
        this.guardianUuids.addAll(guardians);
        this.entityData.set(DATA_GUARDIANS_LEFT, guardians.size());
        this.entityData.set(DATA_SHIELDED, !guardians.isEmpty());
        updateLabel();
    }

    public PowerType getPower() {
        PowerType p = PowerType.byId(this.entityData.get(DATA_POWER_ID));
        return p != null ? p : PowerType.FLIGHT;
    }

    public boolean isShielded() {
        return this.entityData.get(DATA_SHIELDED);
    }

    public int getGuardiansLeft() {
        return this.entityData.get(DATA_GUARDIANS_LEFT);
    }

    public float getAbsorbProgress() {
        return this.entityData.get(DATA_ABSORB_PROGRESS);
    }

    public void setAbsorbProgress(float progress) {
        this.entityData.set(DATA_ABSORB_PROGRESS, Math.max(0f, Math.min(1f, progress)));
    }

    public List<UUID> getGuardianUuids() {
        return guardianUuids;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_POWER_ID, PowerType.FLIGHT.id());
        builder.define(DATA_SHIELDED, true);
        builder.define(DATA_GUARDIANS_LEFT, 0);
        builder.define(DATA_ABSORB_PROGRESS, 0.0f);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isInvulnerable() {
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (this.level().isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !(this.level() instanceof ServerLevel sl)) {
            return InteractionResult.PASS;
        }

        if (isShielded()) {
            sp.displayClientMessage(
                Component.literal("✦ CORE SHIELDED! Defeat " + getGuardiansLeft() + " Meteor Guardian(s) to unlock!")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                true
            );
            Vec3 away = sp.position().subtract(this.position()).normalize().scale(0.95);
            sp.setDeltaMovement(away.x, 0.35, away.z);
            sp.hurtMarked = true;
            sl.playSound(null, this.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.8f, 1.5f);
            return InteractionResult.SUCCESS;
        }

        if (RitualManager.isInRitual(sp)) return InteractionResult.FAIL;

        PowerType power = getPower();
        if (ModAttachments.get(sp).getTier(power) >= ModConfig.INSTANCE.maxPowerTier) {
            sp.displayClientMessage(
                Component.literal(power.displayName() + " is already Max Tier!").withStyle(ChatFormatting.YELLOW),
                true
            );
            return InteractionResult.FAIL;
        }

        RitualManager.startCoreRitual(sp, this);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) return;
        if (!(this.level() instanceof ServerLevel sl)) return;

        // Check living guardians every 10 ticks
        if (this.tickCount % 10 == 0 && isShielded()) {
            Iterator<UUID> it = guardianUuids.iterator();
            int alive = 0;
            while (it.hasNext()) {
                Entity g = sl.getEntity(it.next());
                if (g != null && g.isAlive()) {
                    alive++;
                } else if (g != null && !g.isAlive()) {
                    it.remove();
                } else {
                    // Chunk or entity removed
                    it.remove();
                }
            }
            this.entityData.set(DATA_GUARDIANS_LEFT, alive);
            if (alive == 0) {
                this.entityData.set(DATA_SHIELDED, false);
                sl.playSound(null, this.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2.0f, 1.2f);
                sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 1.0, this.getZ(), 2, 0.5, 0.5, 0.5, 0);
                sl.getServer().getPlayerList().broadcastSystemMessage(
                    Component.literal("✦ The ")
                        .withStyle(ChatFormatting.GOLD)
                        .append(Component.literal(getPower().displayName() + " Meteor Shield").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
                        .append(Component.literal(" has SHATTERED! Right-click the Core to claim the power!").withStyle(ChatFormatting.GOLD)),
                    false
                );
            }
            updateLabel();
        }

        // Ambient visual particles
        if (this.tickCount % 3 == 0) {
            PowerType power = getPower();
            double angle = this.tickCount * 0.18;
            double radius = isShielded() ? 1.85 : 0.95;
            sl.sendParticles(power.dust(1.3f),
                this.getX() + Math.cos(angle) * radius,
                this.getY() + 1.0 + Math.sin(angle * 1.5) * 0.45,
                this.getZ() + Math.sin(angle) * radius,
                1, 0, 0, 0, 0);
            if (isShielded()) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    this.getX() - Math.cos(angle) * radius,
                    this.getY() + 1.0,
                    this.getZ() - Math.sin(angle) * radius,
                    1, 0.05, 0.05, 0.05, 0.01);
            }
        }
    }

    private void updateLabel() {
        PowerType power = getPower();
        if (isShielded()) {
            this.setCustomName(
                Component.literal("✦ " + power.displayName() + " Core ")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal("[SHIELDED: " + getGuardiansLeft() + " Left]").withStyle(ChatFormatting.RED))
            );
        } else {
            this.setCustomName(
                Component.literal("✦ " + power.displayName() + " Core ")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
                    .append(Component.literal("[RIGHT-CLICK TO ABSORB]").withStyle(ChatFormatting.GREEN))
            );
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Power")) this.entityData.set(DATA_POWER_ID, tag.getString("Power"));
        this.entityData.set(DATA_SHIELDED, tag.getBoolean("Shielded"));
        guardianUuids.clear();
        if (tag.contains("Guardians", Tag.TAG_LIST)) {
            ListTag list = tag.getList("Guardians", Tag.TAG_INT_ARRAY);
            for (Tag t : list) {
                guardianUuids.add(NbtUtils.loadUUID(t));
            }
        }
        this.entityData.set(DATA_GUARDIANS_LEFT, guardianUuids.size());
        updateLabel();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("Power", this.entityData.get(DATA_POWER_ID));
        tag.putBoolean("Shielded", isShielded());
        ListTag list = new ListTag();
        for (UUID id : guardianUuids) {
            list.add(NbtUtils.createUUID(id));
        }
        tag.put("Guardians", list);
    }
}
