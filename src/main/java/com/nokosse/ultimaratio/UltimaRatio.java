package com.nokosse.ultimaratio;

import com.mojang.logging.LogUtils;
import com.nokosse.ultimaratio.entity.Rwr;
import com.nokosse.ultimaratio.event.HoldEvents;
import com.nokosse.ultimaratio.event.RemotePilotInteractEvents;
import com.nokosse.ultimaratio.event.VsrRemote;
import com.nokosse.ultimaratio.init.ModBlocks;
import com.nokosse.ultimaratio.init.ModContainers;
import com.nokosse.ultimaratio.init.ModEntities;
import com.nokosse.ultimaratio.init.ModGameRules;
import com.nokosse.ultimaratio.init.ModMenus;
import com.nokosse.ultimaratio.init.ModSounds;
import com.nokosse.ultimaratio.init.ModTabs;
import com.nokosse.ultimaratio.network.ModNetwork;
import fuzs.forgeconfigapiport.api.config.v2.ForgeConfigRegistry;
import net.fabricmc.api.ModInitializer;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

public class UltimaRatio implements ModInitializer {
    public static final String MODID = "ultimaratio";
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        ModBlocks.register();
        ModEntities.register();
        ModMenus.register();
        ModSounds.register();
        ModTabs.register();
        ModNetwork.register();
        ModGameRules.register();
        ForgeConfigRegistry.INSTANCE.register(MODID, ModConfig.Type.COMMON, UltimaRatioConfig.SPEC);
        ModContainers.register();
        RemotePilotInteractEvents.register();
        VsrRemote.register();
        HoldEvents.register();
        Rwr.register();
    }
}
