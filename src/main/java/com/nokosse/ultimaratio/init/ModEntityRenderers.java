package com.nokosse.ultimaratio.init;

import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.client.renderer.Aster30MissileRenderer;
import com.nokosse.ultimaratio.client.renderer.MeteorRenderer;
import com.nokosse.ultimaratio.client.renderer.MicaRenderer;
import com.nokosse.ultimaratio.client.renderer.Agm88Renderer;
import com.nokosse.ultimaratio.client.renderer.ScalpEgRenderer;
import com.nokosse.ultimaratio.client.renderer.CaesarRenderer;
import com.nokosse.ultimaratio.client.renderer.Gf300BlockEntityRenderer;
import com.nokosse.ultimaratio.client.renderer.GcsBlockEntityRenderer;
import com.nokosse.ultimaratio.client.renderer.HadesMissileRenderer;
import com.nokosse.ultimaratio.client.renderer.HadesRenderer;
import com.nokosse.ultimaratio.client.renderer.TriomphantRenderer;
import com.nokosse.ultimaratio.client.renderer.KeraxRenderer;
import com.nokosse.ultimaratio.client.renderer.LoganRenderer;
import com.nokosse.ultimaratio.client.renderer.LoganSwarmRenderer;
import com.nokosse.ultimaratio.client.renderer.LeclercAzurRenderer;
import com.nokosse.ultimaratio.client.renderer.LeclercXlrRenderer;
import com.nokosse.ultimaratio.client.renderer.MambaRenderer;
import com.nokosse.ultimaratio.client.renderer.Mq9ReaperRenderer;
import com.nokosse.ultimaratio.client.renderer.EurofighterRenderer;
import com.nokosse.ultimaratio.client.renderer.F35Renderer;
import com.nokosse.ultimaratio.client.renderer.RafaleRenderer;
import com.nokosse.ultimaratio.client.renderer.A400mRenderer;
import com.nokosse.ultimaratio.client.renderer.RadarTruckRenderer;
import com.nokosse.ultimaratio.client.renderer.ThundartRenderer;
import com.nokosse.ultimaratio.client.renderer.ThundartRocketRenderer;
import com.nokosse.ultimaratio.client.renderer.As350Renderer;
import com.nokosse.ultimaratio.client.renderer.Vsr700Renderer;
import com.nokosse.ultimaratio.client.renderer.Go12Renderer;
import com.nokosse.ultimaratio.client.renderer.TigreRenderer;
import com.nokosse.ultimaratio.client.renderer.VabPRenderer;
import com.nokosse.ultimaratio.client.renderer.VbmrMepacRenderer;
import com.nokosse.ultimaratio.client.renderer.VbmrRenderer;
import com.nokosse.ultimaratio.entity.projectile.HadesMissileEntity;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.Unit;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import com.nokosse.ultimaratio.client.VsrClientEvents;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.gui.screens.MenuScreens;
import com.nokosse.ultimaratio.client.screen.Vsr700Screen;
import com.nokosse.ultimaratio.inventory.F35Menu;
import com.nokosse.ultimaratio.inventory.Mq9Menu;
import com.nokosse.ultimaratio.inventory.Vsr700Menu;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = UltimaRatio.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ModEntityRenderers {
    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.CAESAR.get(), CaesarRenderer::new);
        event.registerEntityRenderer(ModEntities.MAMBA.get(), MambaRenderer::new);
        event.registerEntityRenderer(ModEntities.VL_MICA.get(), c -> new MambaRenderer(c, 1F, 1F));
        event.registerEntityRenderer(ModEntities.HADES.get(), HadesRenderer::new);
        event.registerEntityRenderer(ModEntities.MAMBA_RADAR.get(), RadarTruckRenderer::arabel);
        event.registerEntityRenderer(ModEntities.SAMP_T_NG.get(), RadarTruckRenderer::groundFire);
        event.registerEntityRenderer(ModEntities.THUNDART.get(), ThundartRenderer::new);
        event.registerEntityRenderer(ModEntities.RENAULT_KERAX.get(), KeraxRenderer::new);
        event.registerEntityRenderer(ModEntities.RENAULT_LOGAN.get(), LoganRenderer::new);
        event.registerEntityRenderer(ModEntities.LOGAN_SWARM.get(), LoganSwarmRenderer::new);
        event.registerEntityRenderer(ModEntities.VBMR.get(), VbmrRenderer::new);
        event.registerEntityRenderer(ModEntities.VBMR_SAN.get(), VbmrRenderer::new);
        event.registerEntityRenderer(ModEntities.VAB_P.get(), VabPRenderer::new);
        event.registerEntityRenderer(ModEntities.VAB_SAN.get(), VabPRenderer::new);
        event.registerEntityRenderer(ModEntities.SERVAL.get(), VbmrRenderer::new);
        event.registerEntityRenderer(ModEntities.SERVAL_DSA.get(), VbmrRenderer::new);
        event.registerEntityRenderer(ModEntities.SERVAL_LAD.get(), VbmrRenderer::new);
        event.registerEntityRenderer(ModEntities.VBMR_MEPAC.get(), VbmrMepacRenderer::new);
        event.registerEntityRenderer(ModEntities.LECLERC_XLR.get(), LeclercXlrRenderer::new);
        event.registerEntityRenderer(ModEntities.LECLERC_AZUR.get(), LeclercAzurRenderer::new);
        event.registerEntityRenderer(ModEntities.RAFALE_C.get(), RafaleRenderer::new);
        event.registerEntityRenderer(ModEntities.F35A.get(), F35Renderer::new);
        event.registerEntityRenderer(ModEntities.EUROFIGHTER.get(), EurofighterRenderer::new);
        event.registerEntityRenderer(ModEntities.A400M.get(), A400mRenderer::new);
        event.registerEntityRenderer(ModEntities.AIRDROP_CRATE.get(), com.nokosse.ultimaratio.client.renderer.AirdropCrateRenderer::new);
        event.registerEntityRenderer(ModEntities.VEHICLE_CHUTE.get(), com.nokosse.ultimaratio.client.renderer.VehicleChuteRenderer::new);
        event.registerEntityRenderer(ModEntities.TIGRE.get(), TigreRenderer::new);
        event.registerEntityRenderer(ModEntities.AS350.get(), As350Renderer::new);
        event.registerEntityRenderer(ModEntities.VSR700.get(), Vsr700Renderer::new);
        event.registerEntityRenderer(ModEntities.GO12.get(), Go12Renderer::new);
        event.registerEntityRenderer(ModEntities.BH3.get(), com.nokosse.ultimaratio.client.renderer.Bh3Renderer::new);
        event.registerEntityRenderer(ModEntities.MQ9_REAPER.get(), Mq9ReaperRenderer::new);
        event.registerEntityRenderer(ModEntities.TRIOMPHANT.get(), TriomphantRenderer::new);
        event.registerEntityRenderer(ModEntities.ASTER_30_MISSILE.get(), Aster30MissileRenderer::new);
        event.registerEntityRenderer(ModEntities.MICA.get(), MicaRenderer::new);
        event.registerEntityRenderer(ModEntities.METEOR.get(), MeteorRenderer::new);
        event.registerEntityRenderer(ModEntities.SCALP_EG.get(), ScalpEgRenderer::new);
        event.registerEntityRenderer(ModEntities.AGM_88.get(), Agm88Renderer::new);
        event.registerEntityRenderer(ModEntities.THUNDART_ROCKET.get(), ThundartRocketRenderer::new);
        event.registerEntityRenderer(ModEntities.HADES_MISSILE.get(), HadesMissileRenderer::new);
        event.registerEntityRenderer(ModEntities.M51_MISSILE.get(), HadesMissileRenderer::new); // same assets as the HADES for now
        event.registerBlockEntityRenderer(ModBlocks.GF300_BE.get(), ctx -> new Gf300BlockEntityRenderer("gf300"));
        event.registerBlockEntityRenderer(ModBlocks.GM400_BE.get(), ctx -> new Gf300BlockEntityRenderer("gm400"));
        event.registerBlockEntityRenderer(ModBlocks.GIRAFFE_1X_BE.get(), ctx -> new Gf300BlockEntityRenderer("giraffe_1x"));
        event.registerBlockEntityRenderer(ModBlocks.GCS_BE.get(), ctx -> new GcsBlockEntityRenderer());
    }

    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("vsr700", (gui, graphics, partialTick, width, height) -> VsrClientEvents.renderHud(graphics, width, height));
    }

    @SubscribeEvent
    public static void registerKeys(net.minecraftforge.client.event.RegisterKeyMappingsEvent event) {
        event.register(com.nokosse.ultimaratio.client.A400mClientEvents.CARGO_RAMP);
        event.register(com.nokosse.ultimaratio.client.FighterRadarClient.RADAR_KEY);
    }

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(ModMenus.VSR700.get(), Vsr700Screen<Vsr700Menu>::new));
        event.enqueueWork(() -> MenuScreens.register(ModMenus.MQ9.get(), Vsr700Screen<Mq9Menu>::new));
        event.enqueueWork(() -> MenuScreens.register(ModMenus.F35A.get(), Vsr700Screen<F35Menu>::new));
        event.enqueueWork(() -> MenuScreens.register(ModMenus.A400M.get(), com.nokosse.ultimaratio.client.screen.A400mScreen::new));
        event.enqueueWork(() -> MenuScreens.register(ModMenus.KERAX.get(), com.nokosse.ultimaratio.client.screen.KeraxScreen::new));
        event.enqueueWork(() -> MenuScreens.register(ModMenus.GO12.get(), com.nokosse.ultimaratio.client.screen.Go12Screen::new));
        // the arm pose is a new enum constant: it must exist before the first player is drawn, or HumanoidModel's switch
        // table (sized when it first runs) is one entry short and the game crashes the first time the pose is used
        event.enqueueWork(com.nokosse.ultimaratio.client.M51ItemClient::registerArmPose);
    }

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new SimplePreparableReloadListener<Unit>() {
            @Override
            protected Unit prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
                return Unit.INSTANCE;
            }

            @Override
            protected void apply(Unit object, ResourceManager resourceManager, ProfilerFiller profiler) {
                HadesMissileEntity.ensureClientAssets();
            }
        });
    }
}
