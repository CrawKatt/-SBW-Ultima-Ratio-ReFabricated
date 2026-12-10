package com.nokosse.ultimaratio.network;

import com.atsuishio.superbwarfare.inventory.menu.AbstractVehicleContainerMenu;
import com.nokosse.ultimaratio.entity.MambaEntity;
import com.nokosse.ultimaratio.entity.RadarCarrier;
import com.nokosse.ultimaratio.entity.RadarVehicleEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * The on/off button under a vehicle's inventory: a fighter's radar (its pilot only), a radar truck's radar, a MAMBA or
 * VL MICA's auto fire. Sent by a player riding the vehicle or with its inventory open.
 */
public record FighterRadarToggleMessage(int vehicleId) {
    public static void encode(FighterRadarToggleMessage message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.vehicleId);
    }

    public static FighterRadarToggleMessage decode(FriendlyByteBuf buf) {
        return new FighterRadarToggleMessage(buf.readVarInt());
    }

    public static void handle(FighterRadarToggleMessage message, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            Entity vehicle = player == null ? null : player.level().getEntity(message.vehicleId);
            if (vehicle == null || player.getVehicle() != vehicle
                    && !(player.containerMenu instanceof AbstractVehicleContainerMenu menu && menu.getVehicle() == vehicle)) {
                return;
            }
            if (vehicle instanceof RadarVehicleEntity truck) {
                truck.toggleRadar(player);
            } else if (vehicle instanceof MambaEntity battery) {
                battery.toggleAuto(player);
            } else if (vehicle instanceof RadarCarrier jet && vehicle.getFirstPassenger() == player) {
                jet.ultimaratio$toggleRadar();
            }
        });
        ctx.setPacketHandled(true);
    }
}
