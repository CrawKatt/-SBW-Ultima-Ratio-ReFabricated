package com.nokosse.ultimaratio.client.renderer;

import com.atsuishio.superbwarfare.client.renderer.projectile.BasicProjectileRenderer;
import com.nokosse.ultimaratio.entity.projectile.HadesMissileEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

public class HadesMissileRenderer extends BasicProjectileRenderer<HadesMissileEntity> {
    public HadesMissileRenderer(EntityRendererProvider.Context context) {
        super(context);
        HadesMissileEntity.ensureClientAssets();
    }

    @Override
    public ResourceLocation getTextureLocation(HadesMissileEntity entity) {
        // textures/bedrock/projectile/<entity name>.png: the M51 has its own copy of the HADES one
        return new ResourceLocation("ultimaratio", "textures/bedrock/projectile/" + ForgeRegistries.ENTITY_TYPES.getKey(entity.getType()).getPath() + ".png");
    }
}
