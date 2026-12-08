package com.nokosse.ultimaratio.client.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.client.resources.sounds.SoundInstance;

/** A sound about to be played by the sound engine: listeners may hand back another instance to play instead. */
public interface PlaySoundCallback {
    Event<PlaySoundCallback> EVENT = EventFactory.createArrayBacked(PlaySoundCallback.class, listeners -> sound -> {
        for (PlaySoundCallback listener : listeners) {
            sound = listener.onPlaySound(sound);
        }
        return sound;
    });

    SoundInstance onPlaySound(SoundInstance sound);
}
