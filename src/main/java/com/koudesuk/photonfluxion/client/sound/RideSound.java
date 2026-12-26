package com.koudesuk.photonfluxion.client.sound;

import com.koudesuk.photonfluxion.registry.ModSounds;
import com.koudesuk.photonfluxion.rider.PhotonRideEntity;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Setting off on a beam: one second of vanilla's portal, sliding down from nearly twice its pitch to its own while the player
 * turns into light. Nothing is heard on the way.
 */
public final class RideSound extends AbstractTickableSoundInstance {
    public static final int TICKS = 20;
    private static final int FADE_TICKS = 8;
    private static final float FIRST_PITCH = 1.8F;
    private static final float LAST_PITCH = 1.0F;
    private static final float OWN_VOLUME = 0.18F;
    /** All who set off together make this sound at the same moment, so each makes only its share of it. */
    private static final float PLATFORM_VOLUME = 0.36F;

    private final float full;
    private int age;

    public RideSound(PhotonRideEntity ride, boolean own) {
        super(ModSounds.RIDER_DEPART.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        full = own ? OWN_VOLUME : PLATFORM_VOLUME / ride.riders();
        volume = full;
        pitch = FIRST_PITCH;
        if (own) {
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
        } else {
            Vec3 at = ride.path().light(0.0);
            x = at.x;
            y = at.y;
            z = at.z;
        }
    }

    @Override
    public void tick() {
        if (++age >= TICKS) {
            stop();
            return;
        }
        pitch = Mth.lerp((float) age / TICKS, FIRST_PITCH, LAST_PITCH);
        volume = full * Math.min(1.0F, (float) (TICKS - age) / FADE_TICKS);
    }
}
