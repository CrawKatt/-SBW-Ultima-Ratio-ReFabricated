package com.nokosse.ultimaratio.mixin;

import com.nokosse.ultimaratio.event.custom.PlayerTickCallback;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerTickMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void ultimaratio$firePlayerTickEnd(CallbackInfo ci) {
        PlayerTickCallback.END.invoker().onPlayerTick((Player) (Object) this);
    }
}
