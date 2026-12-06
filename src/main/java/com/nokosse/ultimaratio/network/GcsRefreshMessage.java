package com.nokosse.ultimaratio.network;

import com.nokosse.ultimaratio.event.VsrRemote;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** Client to server, once a second while the GCS list is open: send the drones again (distances move). */
public class GcsRefreshMessage {
    private final BlockPos pos;

    public GcsRefreshMessage(BlockPos pos) {
        this.pos = pos;
    }

    public static void encode(GcsRefreshMessage message, FriendlyByteBuf buf) {
        buf.writeBlockPos(message.pos);
    }

    public static GcsRefreshMessage decode(FriendlyByteBuf buf) {
        return new GcsRefreshMessage(buf.readBlockPos());
    }

    public static void handle(GcsRefreshMessage message, ServerPlayer player) {
        VsrRemote.refreshGcs(player, message.pos);
    }
}
