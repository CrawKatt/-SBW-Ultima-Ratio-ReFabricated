package com.nokosse.ultimaratio.network;

import com.nokosse.ultimaratio.entity.RadarCarrier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;


/** Radar button of a fighter's inventory screen, sent by its pilot. */
public class FighterRadarToggleMessage {
    public static void encode(FighterRadarToggleMessage message, FriendlyByteBuf buf) {
    }

    public static FighterRadarToggleMessage decode(FriendlyByteBuf buf) {
        return new FighterRadarToggleMessage();
    }

    public static void handle(FighterRadarToggleMessage message, ServerPlayer player) {
        if (player.getVehicle() instanceof RadarCarrier jet && player.getVehicle().getFirstPassenger() == player) {
            jet.ultimaratio$toggleRadar();
        }
    }
}
