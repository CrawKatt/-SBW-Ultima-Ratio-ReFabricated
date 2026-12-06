package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.data.vehicle_skin.SkinInfo;
import com.atsuishio.superbwarfare.data.vehicle_skin.VehicleSkin;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * SBW's skin screen titles the default tile "Vanilla" and skips any skin with id "vanilla". When the vehicle's
 * vehicle_skins JSON has a "vanilla" entry (UR: A400M "Armée de l'Air", Tigre "France", Logan "Gris Platine"),
 * that entry's Name titles the default tile instead.
 */
@Mixin(targets = "com.atsuishio.superbwarfare.client.screens.VehicleSkinScreen$SkinSlotButton", remap = false)
public abstract class SkinDefaultNameMixin {
    @Shadow @Final private VehicleEntity previewEntity;

    @ModifyConstant(method = {"renderWidget", "method_48579"}, constant = @Constant(stringValue = "Vanilla"), require = 1)
    private String ultimaratio$defaultName(String name) {
        if (this.previewEntity == null) {
            return name;
        }
        SkinInfo vanilla = VehicleSkin.from(this.previewEntity.getType()).compute().getSkins().stream()
                .filter(s -> "vanilla".equals(s.getId())).findFirst().orElse(null);
        return vanilla != null ? vanilla.getName() : name;
    }
}
