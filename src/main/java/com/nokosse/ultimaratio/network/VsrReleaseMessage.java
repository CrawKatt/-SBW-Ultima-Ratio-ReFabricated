package com.nokosse.ultimaratio.network;

import com.nokosse.ultimaratio.event.VsrRemote;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** The operator pressed SBW's dismount key while flying a drone from a GCS: let go of the controls. */
public class VsrReleaseMessage {
    public static void encode(VsrReleaseMessage message, FriendlyByteBuf buf) {
    }

    public static VsrReleaseMessage decode(FriendlyByteBuf buf) {
        return new VsrReleaseMessage();
    }

    public static void handle(VsrReleaseMessage message, ServerPlayer player) {
        VsrRemote.releaseGcs(player);
    }
}
