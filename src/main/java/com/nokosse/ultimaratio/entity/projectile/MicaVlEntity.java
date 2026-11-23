package com.nokosse.ultimaratio.entity.projectile;

import com.atsuishio.superbwarfare.resource.model.ProjectileModelReloadListener;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.baked.BakedBedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BakedModelInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** MICA VL: the ground-launched MICA flies like the ASTER-30 (instant ignition, launch smoke), with the MICA model. */
public class MicaVlEntity extends Aster30MissileEntity {
    private static final ResourceLocation MODEL = new ResourceLocation("ultimaratio", "projectile/mica");

    public MicaVlEntity(EntityType<? extends MicaVlEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public BakedModelInstance getModelInstance() {
        BakedBedrockModel baked = ProjectileModelReloadListener.INSTANCE.getModel(MODEL);
        return baked == null ? super.getModelInstance() : baked.createInstance();
    }
}
