package com.nokosse.ultimaratio.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.nokosse.ultimaratio.entity.A400mEntity;
import com.nokosse.ultimaratio.network.A400mRampMessage;
import com.nokosse.ultimaratio.network.ModClientNetwork;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public class A400mClientEvents {
    /** Registered in ModEntityRenderers (mod bus). G: free in vanilla and SBW. */
    public static final KeyMapping CARGO_RAMP = new KeyMapping("key.ultimaratio.cargo_ramp",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.ultimaratio");

    public static void register() {
        KeyBindingHelper.registerKeyBinding(CARGO_RAMP);
        ClientTickEvents.END_CLIENT_TICK.register(client -> onClientTick());
    }

    private static void onClientTick() {
        while (CARGO_RAMP.consumeClick()) {
            var player = Minecraft.getInstance().player;
            if (player != null && player.getVehicle() instanceof A400mEntity a400m
                    && a400m.getSeatIndex(player) < A400mEntity.RAMP_SEATS) {
                ModClientNetwork.sendToServer(new A400mRampMessage());
            }
        }
    }
}
