package com.nokosse.ultimaratio.network;

import com.nokosse.ultimaratio.UltimaRatio;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

public final class ModNetwork {
    private static final Map<Class<?>, Message<?>> MESSAGES = new HashMap<>();

    public record Message<M>(ResourceLocation id, Class<M> type, BiConsumer<M, FriendlyByteBuf> encoder,
                             Function<FriendlyByteBuf, M> decoder) {
        public FriendlyByteBuf encode(Object message) {
            FriendlyByteBuf buf = PacketByteBufs.create();
            encoder.accept(type.cast(message), buf);
            return buf;
        }
    }

    private ModNetwork() {
    }

    public static void register() {
        toServer("arm_target", ArmTargetMessage.class, ArmTargetMessage::encode, ArmTargetMessage::decode, ArmTargetMessage::handle);
        toServer("vbmr_decoy", VbmrDecoyMessage.class, VbmrDecoyMessage::encode, VbmrDecoyMessage::decode, VbmrDecoyMessage::handle);
        toServer("vsr_release", VsrReleaseMessage.class, VsrReleaseMessage::encode, VsrReleaseMessage::decode, VsrReleaseMessage::handle);
        toServer("vsr_mark", VsrMarkMessage.class, VsrMarkMessage::encode, VsrMarkMessage::decode, VsrMarkMessage::handle);
        toServer("drone_select", DroneSelectMessage.class, DroneSelectMessage::encode, DroneSelectMessage::decode, DroneSelectMessage::handle);
        toClient("gcs_list", GcsListMessage.class, GcsListMessage::encode, GcsListMessage::decode);
        toServer("gcs_select", GcsSelectMessage.class, GcsSelectMessage::encode, GcsSelectMessage::decode, GcsSelectMessage::handle);
        toServer("gcs_refresh", GcsRefreshMessage.class, GcsRefreshMessage::encode, GcsRefreshMessage::decode, GcsRefreshMessage::handle);
        toClient("gcs_pilot", GcsPilotMessage.class, GcsPilotMessage::encode, GcsPilotMessage::decode);
        toServer("reaper_aim", ReaperAimMessage.class, ReaperAimMessage::encode, ReaperAimMessage::decode, ReaperAimMessage::handle);
        toServer("a400m_ramp", A400mRampMessage.class, A400mRampMessage::encode, A400mRampMessage::decode, A400mRampMessage::handle);
        toServer("hold_load", HoldLoadMessage.class, HoldLoadMessage::encode, HoldLoadMessage::decode, HoldLoadMessage::handle);
        toServer("fighter_radar_toggle", FighterRadarToggleMessage.class, FighterRadarToggleMessage::encode, FighterRadarToggleMessage::decode, FighterRadarToggleMessage::handle);
        toClient("fighter_radar_contacts", FighterRadarContactsMessage.class, FighterRadarContactsMessage::encode, FighterRadarContactsMessage::decode);
        toServer("radar_block_toggle", RadarBlockToggleMessage.class, RadarBlockToggleMessage::encode, RadarBlockToggleMessage::decode, RadarBlockToggleMessage::handle);
        toServer("radar_lock", RadarLockMessage.class, RadarLockMessage::encode, RadarLockMessage::decode, RadarLockMessage::handle);
        toClient("rwr", RwrMessage.class, RwrMessage::encode, RwrMessage::decode);
    }

    @SuppressWarnings("unchecked")
    public static <M> Message<M> message(Class<M> type) {
        return (Message<M>) MESSAGES.get(type);
    }

    public static void sendToPlayer(ServerPlayer player, Object message) {
        Message<?> entry = MESSAGES.get(message.getClass());
        ServerPlayNetworking.send(player, entry.id(), entry.encode(message));
    }

    private static <M> Message<M> add(String name, Class<M> type, BiConsumer<M, FriendlyByteBuf> encoder,
                                      Function<FriendlyByteBuf, M> decoder) {
        Message<M> message = new Message<>(new ResourceLocation(UltimaRatio.MODID, name), type, encoder, decoder);
        MESSAGES.put(type, message);
        return message;
    }

    private static <M> void toServer(String name, Class<M> type, BiConsumer<M, FriendlyByteBuf> encoder,
                                     Function<FriendlyByteBuf, M> decoder, BiConsumer<M, ServerPlayer> handler) {
        Message<M> message = add(name, type, encoder, decoder);
        ServerPlayNetworking.registerGlobalReceiver(message.id(), (server, player, listener, buf, sender) -> {
            M decoded = decoder.apply(buf);
            server.execute(() -> handler.accept(decoded, player));
        });
    }

    private static <M> void toClient(String name, Class<M> type, BiConsumer<M, FriendlyByteBuf> encoder,
                                     Function<FriendlyByteBuf, M> decoder) {
        add(name, type, encoder, decoder);
    }
}
