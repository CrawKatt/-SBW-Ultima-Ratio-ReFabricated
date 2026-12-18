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
import com.atsuishio.superbwarfare.resource.model.ProjectileModelReloadListener;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import com.nokosse.ultimaratio.client.screen.Vsr700Screen;
import com.nokosse.ultimaratio.inventory.F35Menu;
import com.nokosse.ultimaratio.inventory.Mq9Menu;
import com.nokosse.ultimaratio.inventory.Vsr700Menu;

import java.util.Collection;
import java.util.List;

public class ModEntityRenderers {
    public static void register() {
        registerEntityRenderers();
        registerScreens();
        registerReloadListeners();
    }

    private static void registerEntityRenderers() {
        EntityRendererRegistry.register(ModEntities.CAESAR, CaesarRenderer::new);
        EntityRendererRegistry.register(ModEntities.MAMBA, MambaRenderer::new);
        EntityRendererRegistry.register(ModEntities.VL_MICA, c -> new MambaRenderer(c, 1F, 1F));
        EntityRendererRegistry.register(ModEntities.HADES, HadesRenderer::new);
        EntityRendererRegistry.register(ModEntities.MAMBA_RADAR, RadarTruckRenderer::arabel);
        EntityRendererRegistry.register(ModEntities.SAMP_T_NG, RadarTruckRenderer::groundFire);
        EntityRendererRegistry.register(ModEntities.THUNDART, ThundartRenderer::new);
        EntityRendererRegistry.register(ModEntities.RENAULT_KERAX, KeraxRenderer::new);
        EntityRendererRegistry.register(ModEntities.RENAULT_LOGAN, LoganRenderer::new);
        EntityRendererRegistry.register(ModEntities.LOGAN_SWARM, LoganSwarmRenderer::new);
        EntityRendererRegistry.register(ModEntities.VBMR, VbmrRenderer::new);
        EntityRendererRegistry.register(ModEntities.VBMR_SAN, VbmrRenderer::new);
        EntityRendererRegistry.register(ModEntities.VAB_P, VabPRenderer::new);
        EntityRendererRegistry.register(ModEntities.VAB_SAN, VabPRenderer::new);
        EntityRendererRegistry.register(ModEntities.SERVAL, VbmrRenderer::new);
        EntityRendererRegistry.register(ModEntities.SERVAL_DSA, VbmrRenderer::new);
        EntityRendererRegistry.register(ModEntities.SERVAL_LAD, VbmrRenderer::new);
        EntityRendererRegistry.register(ModEntities.VBMR_MEPAC, VbmrMepacRenderer::new);
        EntityRendererRegistry.register(ModEntities.LECLERC_XLR, LeclercXlrRenderer::new);
        EntityRendererRegistry.register(ModEntities.LECLERC_AZUR, LeclercAzurRenderer::new);
        EntityRendererRegistry.register(ModEntities.RAFALE_C, RafaleRenderer::new);
        EntityRendererRegistry.register(ModEntities.F35A, F35Renderer::new);
        EntityRendererRegistry.register(ModEntities.EUROFIGHTER, EurofighterRenderer::new);
        EntityRendererRegistry.register(ModEntities.A400M, A400mRenderer::new);
        EntityRendererRegistry.register(ModEntities.AIRDROP_CRATE, com.nokosse.ultimaratio.client.renderer.AirdropCrateRenderer::new);
        EntityRendererRegistry.register(ModEntities.VEHICLE_CHUTE, com.nokosse.ultimaratio.client.renderer.VehicleChuteRenderer::new);
        EntityRendererRegistry.register(ModEntities.TIGRE, TigreRenderer::new);
        EntityRendererRegistry.register(ModEntities.AS350, As350Renderer::new);
        EntityRendererRegistry.register(ModEntities.VSR700, Vsr700Renderer::new);
        EntityRendererRegistry.register(ModEntities.GO12, Go12Renderer::new);
        EntityRendererRegistry.register(ModEntities.BH3, com.nokosse.ultimaratio.client.renderer.Bh3Renderer::new);
        EntityRendererRegistry.register(ModEntities.MQ9_REAPER, Mq9ReaperRenderer::new);
        EntityRendererRegistry.register(ModEntities.TRIOMPHANT, TriomphantRenderer::new);
        EntityRendererRegistry.register(ModEntities.ASTER_30_MISSILE, Aster30MissileRenderer::new);
        EntityRendererRegistry.register(ModEntities.MICA, MicaRenderer::new);
        EntityRendererRegistry.register(ModEntities.METEOR, MeteorRenderer::new);
        EntityRendererRegistry.register(ModEntities.SCALP_EG, ScalpEgRenderer::new);
        EntityRendererRegistry.register(ModEntities.AGM_88, Agm88Renderer::new);
        EntityRendererRegistry.register(ModEntities.THUNDART_ROCKET, ThundartRocketRenderer::new);
        EntityRendererRegistry.register(ModEntities.HADES_MISSILE, HadesMissileRenderer::new);
        EntityRendererRegistry.register(ModEntities.M51_MISSILE, HadesMissileRenderer::new); // same assets as the HADES for now
        BlockEntityRenderers.register(ModBlocks.GF300_BE, ctx -> new Gf300BlockEntityRenderer("gf300"));
        BlockEntityRenderers.register(ModBlocks.GM400_BE, ctx -> new Gf300BlockEntityRenderer("gm400"));
        BlockEntityRenderers.register(ModBlocks.GIRAFFE_1X_BE, ctx -> new Gf300BlockEntityRenderer("giraffe_1x"));
        BlockEntityRenderers.register(ModBlocks.GCS_BE, ctx -> new GcsBlockEntityRenderer());
    }

    private static void registerScreens() {
        MenuScreens.register(ModMenus.VSR700, Vsr700Screen<Vsr700Menu>::new);
        MenuScreens.register(ModMenus.MQ9, Vsr700Screen<Mq9Menu>::new);
        MenuScreens.register(ModMenus.F35A, Vsr700Screen<F35Menu>::new);
        MenuScreens.register(ModMenus.A400M, com.nokosse.ultimaratio.client.screen.A400mScreen::new);
        MenuScreens.register(ModMenus.KERAX, com.nokosse.ultimaratio.client.screen.KeraxScreen::new);
        MenuScreens.register(ModMenus.GO12, com.nokosse.ultimaratio.client.screen.Go12Screen::new);
    }

    private static void registerReloadListeners() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return new ResourceLocation(UltimaRatio.MODID, "hades_missile_assets");
            }

            @Override
            public Collection<ResourceLocation> getFabricDependencies() {
                return List.of(ProjectileModelReloadListener.INSTANCE.getFabricId());
            }

            @Override
            public void onResourceManagerReload(ResourceManager resourceManager) {
                HadesMissileEntity.ensureClientAssets();
            }
        });
    }
}
