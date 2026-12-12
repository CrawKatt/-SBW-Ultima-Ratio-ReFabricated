package com.nokosse.ultimaratio.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import java.util.function.Consumer;

public final class ModClientNetwork {
    private ModClientNetwork() {
    }

    public static void register() {
        receive(GcsListMessage.class, GcsListMessage::handle);
        receive(GcsPilotMessage.class, GcsPilotMessage::handle);
        receive(FighterRadarContactsMessage.class, FighterRadarContactsMessage::handle);
        receive(RwrMessage.class, RwrMessage::handle);
    }

    public static void sendToServer(Object message) {
        ModNetwork.Message<?> entry = ModNetwork.message(message.getClass());
        ClientPlayNetworking.send(entry.id(), entry.encode(message));
    }

    private static <M> void receive(Class<M> type, Consumer<M> handler) {
        ModNetwork.Message<M> message = ModNetwork.message(type);
        ClientPlayNetworking.registerGlobalReceiver(message.id(), (client, listener, buf, sender) -> {
            M decoded = message.decoder().apply(buf);
            client.execute(() -> handler.accept(decoded));
        });
    }
}
