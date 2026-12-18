package com.nokosse.ultimaratio.network;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.nokosse.ultimaratio.inventory.HoldMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;


/** LOAD in a carrier menu: winch a nearby vehicle into the hold of the carrier whose menu the player has open. */
public class HoldLoadMessage {
    private final int vehicleId;

    public HoldLoadMessage(int vehicleId) {
        this.vehicleId = vehicleId;
    }

    public static void encode(HoldLoadMessage message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.vehicleId);
    }

    public static HoldLoadMessage decode(FriendlyByteBuf buf) {
        return new HoldLoadMessage(buf.readVarInt());
    }

    public static void handle(HoldLoadMessage message, ServerPlayer player) {
        // the hold re-checks range, size and ramp itself: the client's list is only a hint
        if (player.containerMenu instanceof HoldMenu menu && menu.carrier() != null
                && player.containerMenu.stillValid(player) && player.level().getEntity(message.vehicleId) instanceof VehicleEntity v) {
            menu.carrier().hold.loadNearby(v, player);
        }
    }
}
