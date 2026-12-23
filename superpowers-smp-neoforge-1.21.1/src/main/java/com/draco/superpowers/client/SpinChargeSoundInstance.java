package com.draco.superpowers.client;

import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.sound.ModSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

public final class SpinChargeSoundInstance extends AbstractTickableSoundInstance {
    private final Player player;

    public SpinChargeSoundInstance(Player player) {
        super(ModSounds.FLIGHT_SPIN.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.player = player;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.55f;
        this.pitch = 0.65f;
        this.x = player.getX();
        this.y = player.getY();
        this.z = player.getZ();
    }

    @Override
    public void tick() {
        if (player.isRemoved() || !player.isAlive()) {
            this.stop();
            return;
        }
        PlayerPowerData data = ClientPowerState.getData(player.getUUID());
        if (!data.isSpinCharging()) {
            this.stop();
            return;
        }
        float prog = data.spinProgress();
        this.x = player.getX();
        this.y = player.getY();
        this.z = player.getZ();
        // Smooth pitch & volume climb over exact 3 seconds (0.65x -> 2.0x)
        this.pitch = 0.65f + prog * 1.35f;
        this.volume = 0.55f + prog * 0.70f;
    }
}
