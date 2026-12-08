package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.client.screens.TacticalMapScreen;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.nokosse.ultimaratio.entity.Mq9ReaperEntity;
import com.nokosse.ultimaratio.event.VehicleCrew;
import com.nokosse.ultimaratio.network.DroneSelectMessage;
import com.nokosse.ultimaratio.network.ModClientNetwork;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Minecraft;

import java.util.List;

/**
 * "Cruise here" is offered for the vehicle the player rides; a Reaper selected on the map (not flown) counts too.
 * Ordinals 0 and 2 are the two cruise menus (empty ground, selection box) of mouseClicked.
 * A vehicle another player is using drops out of the selection (the server refuses its fire too, RemoteFireMixin).
 */
@Mixin(value = TacticalMapScreen.class, remap = false)
public abstract class TacticalMapScreenMixin {
    @Shadow
    private List<VehicleEntity> getSelectedVehicles() {
        throw new AssertionError();
    }

    @Shadow
    @Final
    private static List<Entity> selectedEntities;

    @Inject(method = {"tick", "method_25393"}, at = @At("HEAD"))
    private void ultimaratio$deselectCrewed(CallbackInfo info) {
        ultimaratio$dropCrewed();
    }

    /** Also right before the selection is used: a box selection can be fired before the next tick. */
    @Inject(method = "getSelectedVehicles", at = @At("HEAD"))
    private void ultimaratio$deselectCrewedBeforeUse(CallbackInfoReturnable<List<VehicleEntity>> info) {
        ultimaratio$dropCrewed();
    }

    private static void ultimaratio$dropCrewed() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            // the map lists far-synced copies without passengers: ask the real entity when the client has it
            selectedEntities.removeIf(e -> VehicleCrew.usedByAnother(player.level().getEntity(e.getId()), player));
        }
    }

    @Redirect(
            method = {"mouseClicked", "method_25402"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getVehicle()Lnet/minecraft/world/entity/Entity;", ordinal = 0, remap = true),
            remap = false
    )
    private Entity ultimaratio$cruiseGround(LocalPlayer player) {
        return ultimaratio$cruiseVehicle(player);
    }

    @Redirect(
            method = {"mouseClicked", "method_25402"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getVehicle()Lnet/minecraft/world/entity/Entity;", ordinal = 2, remap = true),
            remap = false
    )
    private Entity ultimaratio$cruiseBox(LocalPlayer player) {
        return ultimaratio$cruiseVehicle(player);
    }

    private Entity ultimaratio$cruiseVehicle(LocalPlayer player) {
        Entity ridden = player.getVehicle();
        if (ridden != null) {
            return ridden;
        }
        for (VehicleEntity vehicle : getSelectedVehicles()) {
            if (vehicle instanceof Mq9ReaperEntity reaper) {
                ModClientNetwork.sendToServer(new DroneSelectMessage(reaper.getId()));
                return reaper;
            }
        }
        return null;
    }
}
