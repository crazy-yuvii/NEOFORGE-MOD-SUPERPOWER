package com.draco.superpowers.sound;

import com.draco.superpowers.SuperpowersMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
        DeferredRegister.create(Registries.SOUND_EVENT, SuperpowersMod.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHT_SPIN = register("flight_spin");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHT_SONIC_BOOM = register("flight_sonic_boom");
    public static final DeferredHolder<SoundEvent, SoundEvent> PSYCHIC_HUM = register("psychic_hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIND_CONTROL = register("mind_control");
    public static final DeferredHolder<SoundEvent, SoundEvent> METEOR_IMPACT = register("meteor_impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> AWAKENING_BURST = register("awakening_burst");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPEED_BLITZ = register("speed_blitz");
    public static final DeferredHolder<SoundEvent, SoundEvent> TITAN_SLAM = register("titan_slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> PHASE_SHIFT = register("phase_shift");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(SuperpowersMod.id(name)));
    }
}
