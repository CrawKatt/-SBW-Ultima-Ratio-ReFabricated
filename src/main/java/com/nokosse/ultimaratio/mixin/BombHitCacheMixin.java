package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.event.ClientEventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * SBW 0.8.9.2 FPS drop with bombs selected. The "Bomb" HUD direction is the raw vector to the impact
 * point, not a unit vector: the HUD scales it by 512 for its block ray and entity search, so a far
 * impact (beyond loaded chunks) gives rays and boxes of hundreds of thousands of blocks every frame.
 * It also re-runs the impact simulation on each call. As SBW 0.8.10: unit vector, and the impact
 * point ClientEventHandler already computes once per tick.
 */
@Mixin(value = VehicleEntity.class, remap = false)
public abstract class BombHitCacheMixin {
    @Inject(method = {"getVectorFromString(Ljava/lang/String;FI)Lnet/minecraft/world/phys/Vec3;", "getVectorFromString(Ljava/lang/String;FI)Lnet/minecraft/class_243;"}, at = @At("HEAD"), cancellable = true)
    private void ultimaratio$cachedBombVector(String string, float ticks, int seatIndex, CallbackInfoReturnable<Vec3> cir) {
        if (!"Bomb".equals(string)) return;
        VehicleEntity self = (VehicleEntity) (Object) this;
        Entity entity = self.getNthEntity(seatIndex);
        Vec3 pos = ClientEventHandler.bombHitPos;
        Vec3 posO = ClientEventHandler.bombHitPosO;
        // ZERO = not computed for an @AirBomb weapon this tick: compute it here, once
        boolean cached = self.level().isClientSide && entity != null && entity == Minecraft.getInstance().player
                && entity.getVehicle() == self && pos != Vec3.ZERO && posO != Vec3.ZERO;
        Vec3 target = cached ? posO.lerp(pos, ticks) : self.bombHitPos(entity);
        cir.setReturnValue(self.getShootPosForHud(entity, cached ? ticks : 1F).vectorTo(target).normalize());
    }
}
