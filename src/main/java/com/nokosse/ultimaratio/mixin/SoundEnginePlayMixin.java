package com.nokosse.ultimaratio.mixin;

import com.nokosse.ultimaratio.client.event.PlaySoundCallback;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(SoundEngine.class)
public abstract class SoundEnginePlayMixin {
    @ModifyVariable(method = "play", at = @At("HEAD"), argsOnly = true)
    private SoundInstance ultimaratio$firePlaySound(SoundInstance sound) {
        return PlaySoundCallback.EVENT.invoker().onPlaySound(sound);
    }
}
