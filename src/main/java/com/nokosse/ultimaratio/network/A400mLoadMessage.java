package com.nokosse.ultimaratio.network;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.nokosse.ultimaratio.inventory.A400mMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;


/** LOAD in the A400M menu: winch a nearby vehicle into the hold of the A400M whose menu the player has open. */
public class A400mLoadMessage {
    private final int vehicleId;

    public A400mLoadMessage(int vehicleId) {
        this.vehicleId = vehicleId;
    }

    public static void encode(A400mLoadMessage message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.vehicleId);
    }

    public static A400mLoadMessage decode(FriendlyByteBuf buf) {
        return new A400mLoadMessage(buf.readVarInt());
    }

    public static void handle(A400mLoadMessage message, ServerPlayer player) {
        // the hold re-checks range, size and ramp itself: the client's list is only a hint
        if (player.containerMenu instanceof A400mMenu menu && menu.a400m() != null
                && menu.stillValid(player) && player.level().getEntity(message.vehicleId) instanceof VehicleEntity v) {
            menu.a400m().hold.loadNearby(v);
        }
    }
}
