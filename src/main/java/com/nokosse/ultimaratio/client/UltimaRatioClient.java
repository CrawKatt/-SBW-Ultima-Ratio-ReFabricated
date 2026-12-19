package com.nokosse.ultimaratio.client;

import com.nokosse.ultimaratio.init.ModEntityRenderers;
import com.nokosse.ultimaratio.network.ModClientNetwork;
import net.fabricmc.api.ClientModInitializer;

public class UltimaRatioClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModEntityRenderers.register();
        ModClientNetwork.register();
        M51ItemClient.register();
        Go12ItemClient.register();
        M51CarryLayer.register();
        M51ClientEvents.register();
        ThundartClientEvents.register();
        ThundartHud.register();
        VbmrClientEvents.register();
        VsrClientEvents.register();
        UrContainerIcon.register();
        A400mClientEvents.register();
        RafaleCameraShake.register();
        RafaleSounds.register();
        FighterRadarClient.register();
        ArmClient.register();
        RadarSkyClient.register();
        RwrClient.register();
        LieSeatClient.register();
        VabPClientEvents.register();
        CannonSmokeClient.register();
    }
}
