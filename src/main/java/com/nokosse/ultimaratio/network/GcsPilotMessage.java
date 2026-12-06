package com.nokosse.ultimaratio.network;

import com.nokosse.ultimaratio.client.VsrClientEvents;
import net.minecraft.network.FriendlyByteBuf;

/** Server to client: the drone flown from a GCS (its UUID), or "" once the link ends. */
public class GcsPilotMessage {
    private final String drone;

    public GcsPilotMessage(String drone) {
        this.drone = drone;
    }

    public static void encode(GcsPilotMessage message, FriendlyByteBuf buf) {
        buf.writeUtf(message.drone);
    }

    public static GcsPilotMessage decode(FriendlyByteBuf buf) {
        return new GcsPilotMessage(buf.readUtf());
    }

    public static void handle(GcsPilotMessage message) {
        VsrClientEvents.setGcsDrone(message.drone);
    }
}
