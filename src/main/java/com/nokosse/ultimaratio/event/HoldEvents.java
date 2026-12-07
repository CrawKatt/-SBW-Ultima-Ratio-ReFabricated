package com.nokosse.ultimaratio.event;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.entity.HoldVehicleEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Dismounts around the carrier hold (server only: the client follows the server's passenger packets).
 * A carried vehicle leaves the plane only through the hold (unload, drop) or when the plane goes. A player leaving a
 * carried vehicle takes the carrier's last free passenger seat (the first free one counting from the back), or stays in
 * the vehicle if there is none.
 */
@Mod.EventBusSubscriber(modid = UltimaRatio.MODID)
public final class HoldEvents {
    /** Set while a player is moved from a carried vehicle to a plane seat: that dismount is ours. */
    private static boolean moving;

    private HoldEvents() {
    }

    @SubscribeEvent
    public static void onMount(EntityMountEvent event) {
        if (!event.isDismounting() || event.getLevel().isClientSide || moving) {
            return;
        }
        if (event.getEntityMounting() instanceof VehicleEntity v && event.getEntityBeingMounted() instanceof HoldVehicleEntity plane) {
            if (!plane.hold.isReleasing() && !plane.isRemoved() && !plane.isWreck() && !v.isRemoved()) {
                event.setCanceled(true); // e.g. SBW's "unload passengers" key: it would throw the vehicle out mid-air
            }
            return;
        }
        if (event.getEntityMounting() instanceof ServerPlayer player && event.getEntityBeingMounted() instanceof VehicleEntity v
                && v.getVehicle() instanceof HoldVehicleEntity plane && !player.hasDisconnected() && player.isAlive()) {
            int seat = -1;
            for (int i = plane.getMaxPassengers() - 1; i >= plane.reservedSeats() && seat < 0; i--) {
                if (plane.getNthEntity(i) == null) {
                    seat = i;
                }
            }
            event.setCanceled(true);
            if (seat < 0) {
                player.displayClientMessage(Component.translatable("msg.ultimaratio.hold.no_seat").withStyle(ChatFormatting.YELLOW), true);
                return;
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
        }
    }
}
