package com.nokosse.ultimaratio.client.renderer;

import com.atsuishio.superbwarfare.client.renderer.projectile.BasicProjectileRenderer;
import com.nokosse.ultimaratio.entity.projectile.Agm88Entity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** The AGM-88 wears SBW's AGM-65 model and texture (Agm88Entity.getModelInstance). */
public class Agm88Renderer extends BasicProjectileRenderer<Agm88Entity> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("superbwarfare", "textures/bedrock/projectile/agm_65.png");

    public Agm88Renderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Agm88Entity entity) {
        return TEXTURE;
    }
}
