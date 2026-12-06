package com.nokosse.ultimaratio.network;

import com.nokosse.ultimaratio.event.VsrRemote;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** Client to server: fly this drone from this GCS (checked again by VsrRemote). */
public class GcsSelectMessage {
    private final BlockPos pos;
    private final UUID drone;

    public GcsSelectMessage(BlockPos pos, UUID drone) {
        this.pos = pos;
        this.drone = drone;
    }

    public static void encode(GcsSelectMessage message, FriendlyByteBuf buf) {
        buf.writeBlockPos(message.pos);
        buf.writeUUID(message.drone);
    }

    public static GcsSelectMessage decode(FriendlyByteBuf buf) {
        return new GcsSelectMessage(buf.readBlockPos(), buf.readUUID());
    }

    public static void handle(GcsSelectMessage message, ServerPlayer player) {
        VsrRemote.selectFromGcs(player, message.pos, message.drone);
    }
}
