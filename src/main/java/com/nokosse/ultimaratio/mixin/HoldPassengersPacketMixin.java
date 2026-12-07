package com.nokosse.ultimaratio.mixin;

import com.nokosse.ultimaratio.entity.HoldVehicleEntity;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/**
 * SBW sends a vehicle's passengers as its seat list; the A400M's carried vehicles have no seat, so their ids are added
 * after it (priority above SBW's mixin: runs after it). The client mounts them past the last seat: HoldVehicleEntity takes them.
 */
@Mixin(value = ClientboundSetPassengersPacket.class, priority = 1100)
public abstract class HoldPassengersPacketMixin {
    @Mutable
    @Shadow
    @Final
    private int[] passengers;

    @Inject(method = "<init>(Lnet/minecraft/world/entity/Entity;)V", at = @At("RETURN"))
    private void ultimaratio$carried(Entity entity, CallbackInfo ci) {
        if (entity instanceof HoldVehicleEntity plane && !plane.carried().isEmpty()) {
            int[] ids = Arrays.copyOf(this.passengers, this.passengers.length + plane.carried().size());
            for (int i = 0; i < plane.carried().size(); i++) {
                ids[this.passengers.length + i] = plane.carried().get(i).getId();
            }
            this.passengers = ids;
        }
    }
}
