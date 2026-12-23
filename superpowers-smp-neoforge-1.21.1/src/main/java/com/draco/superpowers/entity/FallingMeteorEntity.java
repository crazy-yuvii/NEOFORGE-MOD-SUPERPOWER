package com.draco.superpowers.entity;

import com.draco.superpowers.power.MeteorManager;
import com.draco.superpowers.power.PowerType;
import com.draco.superpowers.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FallingMeteorEntity extends Entity {
    private static final EntityDataAccessor<String> DATA_POWER_ID =
        SynchedEntityData.defineId(FallingMeteorEntity.class, EntityDataSerializers.STRING);

    private Vec3 targetPos = Vec3.ZERO;
    private int craterRadius = 0;
    private MeteorManager.Difficulty difficulty = MeteorManager.Difficulty.HARD;
    private boolean impacted = false;

    public FallingMeteorEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void configure(PowerType power, Vec3 targetPos, int craterRadius, MeteorManager.Difficulty difficulty) {
        this.entityData.set(DATA_POWER_ID, power.id());
        this.targetPos = targetPos;
        this.craterRadius = Math.max(0, Math.min(12, craterRadius));
        this.difficulty = difficulty;
    }

    public PowerType getPower() {
        PowerType p = PowerType.byId(this.entityData.get(DATA_POWER_ID));
        return p != null ? p : PowerType.FLIGHT;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_POWER_ID, PowerType.FLIGHT.id());
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            PowerType p = getPower();
            for (int i = 0; i < 4; i++) {
                this.level().addParticle(ParticleTypes.FLAME,
                    this.getX() + (random.nextDouble() - 0.5) * 1.4,
                    this.getY() + 0.8 + (random.nextDouble() - 0.5) * 1.4,
                    this.getZ() + (random.nextDouble() - 0.5) * 1.4,
                    0, 0.08, 0);
                this.level().addParticle(p.dust(1.8f),
                    this.getX() + (random.nextDouble() - 0.5) * 1.6,
                    this.getY() + 0.8 + (random.nextDouble() - 0.5) * 1.6,
                    this.getZ() + (random.nextDouble() - 0.5) * 1.6,
                    0, 0.05, 0);
            }
            this.level().addParticle(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1.0, this.getZ(), 0, 0.12, 0);
            return;
        }

        if (impacted || !(this.level() instanceof ServerLevel sl)) return;

        Vec3 toTarget = targetPos.subtract(this.position());
        double dist = toTarget.length();
        double speed = 2.65;

        if (dist <= speed + 0.6 || this.tickCount > 120) {
            this.setPos(targetPos.x, targetPos.y, targetPos.z);
            performImpact(sl);
            return;
        }

        Vec3 step = toTarget.normalize().scale(speed);
        this.setPos(this.getX() + step.x, this.getY() + step.y, this.getZ() + step.z);

        if (this.tickCount % 2 == 0) {
            PowerType p = getPower();
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 1.0, this.getZ(), 4, 0.5, 0.5, 0.5, 0.02);
            sl.sendParticles(p.dust(2.0f), this.getX(), this.getY() + 0.9, this.getZ(), 6, 0.6, 0.6, 0.6, 0.04);
        }
        if (this.tickCount % 8 == 0) {
            sl.playSound(null, this.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2.5f, 0.45f);
        }
    }

    private void performImpact(ServerLevel sl) {
        impacted = true;
        PowerType power = getPower();
        BlockPos center = BlockPos.containing(targetPos);

        // Optional customizable crater (0 = zero block damage)
        if (craterRadius > 0) {
            int r = craterRadius;
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r / 2; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        double d = Math.sqrt(dx * dx + (dy * 1.4) * (dy * 1.4) + dz * dz);
                        if (d <= r) {
                            BlockPos bp = center.offset(dx, dy, dz);
                            if (sl.getBlockState(bp).getDestroySpeed(sl, bp) >= 0.0f) {
                                if (dy == -r / 2 && d > r - 1.5 && random.nextFloat() < 0.4f) {
                                    sl.setBlock(bp, Blocks.MAGMA_BLOCK.defaultBlockState(), 3);
                                } else {
                                    sl.setBlock(bp, Blocks.AIR.defaultBlockState(), 3);
                                }
                            }
                        }
                    }
                }
            }
            // Place solid obsidian pedestal under the core
            sl.setBlock(center.below(), Blocks.CRYING_OBSIDIAN.defaultBlockState(), 3);
        }

        // Shockwave damage & knockback
        AABB box = new AABB(targetPos, targetPos).inflate(10.0);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box)) {
            Vec3 push = e.position().subtract(targetPos);
            if (push.lengthSqr() < 0.01) push = new Vec3(0, 1, 0);
            Vec3 norm = push.normalize();
            e.push(norm.x * 1.6, 0.85, norm.z * 1.6);
            e.hurtMarked = true;
        }

        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, targetPos.x, targetPos.y + 1.0, targetPos.z, 3, 1.5, 0.5, 1.5, 0);
        sl.sendParticles(power.dust(2.5f), targetPos.x, targetPos.y + 1.2, targetPos.z, 60, 3.0, 1.5, 3.0, 0.15);
        sl.playSound(null, center, ModSounds.METEOR_IMPACT.get(), SoundSource.HOSTILE, 4.0f, 0.9f);
        sl.playSound(null, center, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.0f, 0.65f);

        MeteorManager.spawnLandedCore(sl, targetPos.add(0, 0.25, 0), power, difficulty);
        this.discard();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Power")) this.entityData.set(DATA_POWER_ID, tag.getString("Power"));
        this.targetPos = new Vec3(tag.getDouble("Tx"), tag.getDouble("Ty"), tag.getDouble("Tz"));
        this.craterRadius = tag.getInt("Crater");
        this.difficulty = MeteorManager.Difficulty.byName(tag.getString("Difficulty"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("Power", this.entityData.get(DATA_POWER_ID));
        tag.putDouble("Tx", targetPos.x);
        tag.putDouble("Ty", targetPos.y);
        tag.putDouble("Tz", targetPos.z);
        tag.putInt("Crater", craterRadius);
        tag.putString("Difficulty", difficulty.name());
    }
}
