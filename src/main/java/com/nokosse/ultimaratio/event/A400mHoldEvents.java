package com.nokosse.ultimaratio.event;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.nokosse.ultimaratio.entity.A400mEntity;
import com.nokosse.ultimaratio.event.custom.EntityDismountCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Dismounts around the A400M hold (server only: the client follows the server's passenger packets).
 * A carried vehicle leaves the plane only through the hold (unload, drop) or when the plane goes. A player leaving a
 * carried vehicle takes the A400M's last free passenger seat (the first free one counting from the back), or stays in
 * the vehicle if there is none.
 */
public final class A400mHoldEvents {
    /** Set while a player is moved from a carried vehicle to a plane seat: that dismount is ours. */
    private static boolean moving;

    private A400mHoldEvents() {
    }

    public static void register() {
        EntityDismountCallback.EVENT.register(A400mHoldEvents::onDismount);
    }

    private static boolean onDismount(Entity passenger, Entity vehicle) {
        if (passenger.level().isClientSide || moving) {
            return true;
        }
        if (passenger instanceof VehicleEntity v && vehicle instanceof A400mEntity plane) {
            // e.g. SBW's "unload passengers" key: it would throw the vehicle out mid-air
            return plane.hold.isReleasing() || plane.isRemoved() || plane.isWreck() || v.isRemoved();
        }
        if (passenger instanceof ServerPlayer player && vehicle instanceof VehicleEntity v
                && v.getVehicle() instanceof A400mEntity plane && !player.hasDisconnected() && player.isAlive()) {
            int seat = -1;
            for (int i = plane.getMaxPassengers() - 1; i >= A400mEntity.RAMP_SEATS && seat < 0; i--) {
                if (plane.getNthEntity(i) == null) {
                    seat = i;
                }
            }
            if (seat < 0) {
                player.displayClientMessage(Component.translatable("msg.ultimaratio.hold.no_seat").withStyle(ChatFormatting.YELLOW), true);
                return false;
            }
            int index = seat;
            moving = true;
            plane.setEntityIndexOverride(e -> e == player ? index : -1);
            try {
                player.startRiding(plane, true);
            } finally {
                plane.setEntityIndexOverride(null);
                moving = false;
            }
            return false;
        }
        return true;
    }
}
