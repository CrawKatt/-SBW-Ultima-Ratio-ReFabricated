package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.event.ClientEventHandler;
import com.atsuishio.superbwarfare.tools.SeekTool;
import com.nokosse.ultimaratio.UltimaRatioConfig;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** SBW's vehicle missile lock (X): an airplane's air-to-air missiles (anti-air ammo) lock nothing on the ground or the water (config). */
@Mixin(value = ClientEventHandler.class, remap = false)
public abstract class VehicleSeekFilterMixin {
    @Redirect(method = "vehicleWeaponSeeking",
            at = @At(value = "INVOKE", target = "Lcom/atsuishio/superbwarfare/tools/SeekTool$Builder;noVehicle()Lcom/atsuishio/superbwarfare/tools/SeekTool$Builder;"))
    private SeekTool.Builder ultimaratio$filter(SeekTool.Builder builder, Player player) {
        builder.noVehicle();
        if (!(player.getVehicle() instanceof VehicleEntity vehicle) || vehicle.getGunData(player) == null) {
            return builder;
        }
        String ammo = vehicle.getGunData(player).selectedAmmoConsumer().getAmmo();
        if (UltimaRatioConfig.AIR_TO_AIR_NO_GROUND_LOCK.get() && ammo != null && ammo.contains("anti_air")
                && vehicle.computed().getType() == VehicleType.AIRPLANE) {
            return builder.custom(e -> !SeekTool.ON_GROUND_HEIGHT.test(e.getRootVehicle(), 1.0));
        }
        return builder;
    }
}
