package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType;
import com.atsuishio.superbwarfare.entity.projectile.SmallCannonShellEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.entity.vehicle.damage.DamageModifier;
import com.nokosse.ultimaratio.UltimaRatioConfig;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Dogfights with guns only never ended: an aircraft's cannon does more damage to another aircraft (config), applied after
 * the target's own damage modifiers so it is a true multiple. Ground targets, helicopters and troops are unchanged.
 */
@Mixin(value = VehicleEntity.class, remap = false)
public abstract class JetCannonDamageMixin {
    @Redirect(method = {"hurt", "method_5643"}, remap = false, at = @At(value = "INVOKE", remap = true,
            target = "Lcom/atsuishio/superbwarfare/entity/vehicle/damage/DamageModifier;compute(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float ultimaratio$airToAirCannon(DamageModifier modifier, Entity target, DamageSource source, float amount) {
        float damage = modifier.compute(target, source, amount);
        if (source.getDirectEntity() instanceof SmallCannonShellEntity && source.getEntity() != null
                && source.getEntity().getVehicle() instanceof VehicleEntity shooter
                && shooter.computed().getType() == VehicleType.AIRPLANE
                && ((VehicleEntity) target).computed().getType() == VehicleType.AIRPLANE) {
            damage *= UltimaRatioConfig.JET_CANNON_AIR_MULTIPLIER.get().floatValue();
        }
        return damage;
    }
}
