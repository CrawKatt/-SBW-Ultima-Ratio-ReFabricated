package com.nokosse.ultimaratio.network;

import com.nokosse.ultimaratio.entity.VbmrEntity;
import com.nokosse.ultimaratio.entity.VbmrMepacEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

public class VbmrDecoyMessage {
    public static void encode(VbmrDecoyMessage message, FriendlyByteBuf buf) {
    }

    public static VbmrDecoyMessage decode(FriendlyByteBuf buf) {
        return new VbmrDecoyMessage();
    }

    public static void handle(VbmrDecoyMessage message, ServerPlayer player) {
        if (player.getVehicle() instanceof VbmrMepacEntity mepac) {
            if (mepac.getSeatIndex(player) == VbmrMepacEntity.MACHINE_GUN_SEAT) {
                mepac.setDecoyInputDown(true);
            }
            return;
        }
        if (!(player.getVehicle() instanceof VbmrEntity vbmr)) {
            return;
        }
        if (vbmr.getSeatIndex(player) != vbmr.getTurretControllerIndex()) {
            return;
        }
        vbmr.setDecoyInputDown(true);
    }
}
