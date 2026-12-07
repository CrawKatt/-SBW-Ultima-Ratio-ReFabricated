package com.nokosse.ultimaratio.event;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Who is using a vehicle, for the tactical map's remote control. */
public final class VehicleCrew {
    private VehicleCrew() {
    }

    /** A player other than this one is aboard, or flies it (a drone's remote operator is its first passenger). */
    public static boolean usedByAnother(@Nullable Entity vehicle, Player player) {
        if (vehicle == null || vehicle == player.getVehicle()) {
            return false;
        }
        if (vehicle.getFirstPassenger() instanceof Player first && first != player) {
            return true;
        }
        return vehicle.getPassengers().stream().anyMatch(p -> p instanceof Player && p != player);
    }
}
