package com.nokosse.ultimaratio.network;

import com.nokosse.ultimaratio.entity.RadarCarrier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Radar button of a fighter's inventory screen, sent by its pilot. */
public class FighterRadarToggleMessage {
    public static void encode(FighterRadarToggleMessage message, FriendlyByteBuf buf) {
    }

    public static FighterRadarToggleMessage decode(FriendlyByteBuf buf) {
        return new FighterRadarToggleMessage();
    }

    public static void handle(FighterRadarToggleMessage message, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null && player.getVehicle() instanceof RadarCarrier jet
                    && player.getVehicle().getFirstPassenger() == player) {
                jet.ultimaratio$toggleRadar();
            }
        });
        ctx.setPacketHandled(true);
    }
}
