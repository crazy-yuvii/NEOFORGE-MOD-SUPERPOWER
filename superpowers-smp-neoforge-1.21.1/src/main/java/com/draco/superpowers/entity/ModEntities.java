package com.draco.superpowers.entity;

import com.draco.superpowers.SuperpowersMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
        DeferredRegister.create(Registries.ENTITY_TYPE, SuperpowersMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<FallingMeteorEntity>> FALLING_METEOR =
        ENTITIES.register("falling_meteor", () -> EntityType.Builder.<FallingMeteorEntity>of(
            FallingMeteorEntity::new, MobCategory.MISC
        ).sized(1.8f, 1.8f).clientTrackingRange(16).updateInterval(1).build("falling_meteor"));

    public static final DeferredHolder<EntityType<?>, EntityType<MeteorCoreEntity>> METEOR_CORE =
        ENTITIES.register("meteor_core", () -> EntityType.Builder.<MeteorCoreEntity>of(
            MeteorCoreEntity::new, MobCategory.MISC
        ).sized(1.2f, 2.0f).clientTrackingRange(16).updateInterval(2).build("meteor_core"));
}
