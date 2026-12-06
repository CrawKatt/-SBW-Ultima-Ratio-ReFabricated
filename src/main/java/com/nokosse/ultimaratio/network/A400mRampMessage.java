package com.nokosse.ultimaratio.network;

import com.nokosse.ultimaratio.entity.A400mEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;


/** Cargo ramp key, sent by the A400M pilot or co-pilot. */
public class A400mRampMessage {
    public static void encode(A400mRampMessage message, FriendlyByteBuf buf) {
    }

    public static A400mRampMessage decode(FriendlyByteBuf buf) {
        return new A400mRampMessage();
    }

    public static void handle(A400mRampMessage message, ServerPlayer player) {
        if (player.getVehicle() instanceof A400mEntity a400m
                && a400m.getSeatIndex(player) < A400mEntity.RAMP_SEATS) {
            a400m.toggleRamp();
        }
    }
}
