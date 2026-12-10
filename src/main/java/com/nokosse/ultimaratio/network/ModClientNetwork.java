package com.nokosse.ultimaratio.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class ModClientNetwork {
    private ModClientNetwork() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(GcsListMessage.TYPE, GcsListMessage::handle);
        ClientPlayNetworking.registerGlobalReceiver(GcsPilotMessage.TYPE, GcsPilotMessage::handle);
    }
}
