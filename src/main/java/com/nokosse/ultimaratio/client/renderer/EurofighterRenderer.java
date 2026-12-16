package com.nokosse.ultimaratio.client.renderer;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Eurofighter Typhoon: the Rafale renderer with its own dashboard model and EJ200 nozzles (petals: RafaleRenderer). */
public class EurofighterRenderer extends RafaleRenderer {
    private static final ResourceLocation COMMANDS =
            new ResourceLocation("ultimaratio", "models/bedrock/vehicle/eurofighter_commands.geo.json");

    public EurofighterRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected ResourceLocation commandsModel() {
        return COMMANDS;
    }

    // EJ200 nozzle, measured on the geo: exit ring 5.4 px behind the turbine pivot, inner radius ~6 px.
    @Override
    protected float nozzleZ() {
        return 0.34F;
    }

    @Override
    protected float nozzleR() {
        return 0.38F;
    }
}
