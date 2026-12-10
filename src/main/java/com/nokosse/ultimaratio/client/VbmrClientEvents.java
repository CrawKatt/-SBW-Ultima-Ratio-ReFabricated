package com.nokosse.ultimaratio.client;

import com.atsuishio.superbwarfare.init.ModKeyMappings;
import com.nokosse.ultimaratio.entity.VbmrEntity;
import com.nokosse.ultimaratio.entity.VbmrMepacEntity;
import com.nokosse.ultimaratio.network.VbmrDecoyMessage;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class VbmrClientEvents {
    private static boolean decoyWasDown;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> onClientTick());
    }

    private static void onClientTick() {
        boolean down = ModKeyMappings.RELEASE_DECOY.isDown();
        boolean pressed = down && !decoyWasDown;
        decoyWasDown = down;
        if (!pressed) {
            return;
        }
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        if (player.getVehicle() instanceof VbmrMepacEntity mepac) {
            if (mepac.getSeatIndex(player) == VbmrMepacEntity.MACHINE_GUN_SEAT) {
                ClientPlayNetworking.send(new VbmrDecoyMessage());
            }
            return;
        }
        if (!(player.getVehicle() instanceof VbmrEntity vbmr)) {
            return;
        }
        if (vbmr.getSeatIndex(player) != vbmr.getTurretControllerIndex()) {
            return;
        }
        ClientPlayNetworking.send(new VbmrDecoyMessage());
    }
}
