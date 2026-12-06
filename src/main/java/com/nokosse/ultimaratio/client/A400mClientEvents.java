package com.nokosse.ultimaratio.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.entity.A400mEntity;
import com.nokosse.ultimaratio.network.A400mRampMessage;
import com.nokosse.ultimaratio.network.ModNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = UltimaRatio.MODID, value = Dist.CLIENT)
public class A400mClientEvents {
    /** Registered in ModEntityRenderers (mod bus). G: free in vanilla and SBW. */
    public static final KeyMapping CARGO_RAMP = new KeyMapping("key.ultimaratio.cargo_ramp",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.ultimaratio");

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        while (CARGO_RAMP.consumeClick()) {
            var player = Minecraft.getInstance().player;
            if (player != null && player.getVehicle() instanceof A400mEntity a400m
                    && a400m.getSeatIndex(player) < A400mEntity.RAMP_SEATS) {
                ModNetwork.CHANNEL.sendToServer(new A400mRampMessage());
            }
        }
    }
}
