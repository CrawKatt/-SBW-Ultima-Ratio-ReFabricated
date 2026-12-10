package com.nokosse.ultimaratio.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class ModNetwork {
    private ModNetwork() {
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(VbmrDecoyMessage.TYPE, VbmrDecoyMessage.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(VbmrDecoyMessage.TYPE, VbmrDecoyMessage::handle);
        PayloadTypeRegistry.playC2S().register(VsrReleaseMessage.TYPE, VsrReleaseMessage.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(VsrReleaseMessage.TYPE, VsrReleaseMessage::handle);
        PayloadTypeRegistry.playC2S().register(VsrMarkMessage.TYPE, VsrMarkMessage.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(VsrMarkMessage.TYPE, VsrMarkMessage::handle);
        PayloadTypeRegistry.playC2S().register(DroneSelectMessage.TYPE, DroneSelectMessage.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(DroneSelectMessage.TYPE, DroneSelectMessage::handle);
        PayloadTypeRegistry.playS2C().register(GcsListMessage.TYPE, GcsListMessage.CODEC);
        PayloadTypeRegistry.playC2S().register(GcsSelectMessage.TYPE, GcsSelectMessage.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(GcsSelectMessage.TYPE, GcsSelectMessage::handle);
        PayloadTypeRegistry.playC2S().register(GcsRefreshMessage.TYPE, GcsRefreshMessage.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(GcsRefreshMessage.TYPE, GcsRefreshMessage::handle);
        PayloadTypeRegistry.playS2C().register(GcsPilotMessage.TYPE, GcsPilotMessage.CODEC);
        PayloadTypeRegistry.playC2S().register(ReaperAimMessage.TYPE, ReaperAimMessage.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ReaperAimMessage.TYPE, ReaperAimMessage::handle);
    }
}
