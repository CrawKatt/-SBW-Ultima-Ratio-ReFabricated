package com.nokosse.ultimaratio.client.renderer;

import com.atsuishio.superbwarfare.client.model.entity.VehicleModelInstance;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nokosse.ultimaratio.entity.RafaleEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

/** F-35A: the Rafale renderer (turbine spin, afterburner plume) without the Rafale's dashboard model. */
public class F35Renderer extends RafaleRenderer {
    public F35Renderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** Both rudders follow SBW's yaw channel around their canted hinge (local Y of the bone), like the A-10's. */
    @Override
    public void transformCustomModelPart(RafaleEntity entity, VehicleModelInstance instance, PoseStack poseStack,
                                         float entityYaw, float partialTicks) {
        super.transformCustomModelPart(entity, instance, poseStack, entityYaw, partialTicks);
        if (entity.isWreck()) {
            return;
        }
        // Stabilators: the elevator channels, as on the Rafale's canards (move_wingLB / RB).
        this.flap(instance, "move_tailWingHL", Mth.lerp(partialTicks, entity.getFlap2LRotO(), entity.getFlap2LRot()));
        this.flap(instance, "move_tailWingHR", Mth.lerp(partialTicks, entity.getFlap2RRotO(), entity.getFlap2RRot()));
        float yaw = Mth.clamp(Mth.lerp(partialTicks, entity.getFlap3RotO(), entity.getFlap3Rot()), -20F, 20F);
        for (String name : new String[]{"move_rudderL", "move_rudderR"}) {
            var rudder = instance.getBone(name);
            if (rudder != null && rudder.rotation != null) {
                rudder.rotation.set(rudder.definition().bindRotation());
                rudder.rotation.rotateY(yaw * Mth.DEG_TO_RAD);
            }
        }
    }

    @Override
    protected boolean hasCommands() {
        return false;
    }

    // The Eurofighter's EJ200 nozzle scaled 1.35x (petal radii 7.9 / 11.4 px against 5.8 / 8.4): its plume values x1.35.
    @Override
    protected float nozzleZ() {
        return 0.46F;
    }

    @Override
    protected float nozzleR() {
        return 0.51F;
    }
}
