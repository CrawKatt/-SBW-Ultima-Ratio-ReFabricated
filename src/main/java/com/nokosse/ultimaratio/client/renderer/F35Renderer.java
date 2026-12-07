package com.nokosse.ultimaratio.client.renderer;

import com.atsuishio.superbwarfare.client.model.entity.VehicleModelInstance;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import com.atsuishio.superbwarfare.entity.projectile.FastThrowableProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nokosse.ultimaratio.entity.RafaleEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import org.joml.Quaternionf;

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

    /** SBW only knows one dummy per round (dummy_0_1_n); here each ammo has its own place: dummy_0_1_n-amraam / -bomb. */
    @Override
    public void renderCustomPart(RafaleEntity entity, VehicleModelInstance instance, PoseStack poseStack, float entityYaw,
                                 float partialTicks, MultiBufferSource buffer, int packedLight) {
        super.renderCustomPart(entity, instance, poseStack, entityYaw, partialTicks, buffer, packedLight);
        var data = entity.getGunData(0, 1);
        if (entity.getHealth() < 0 || data == null) {
            return;
        }
        var info = data.get(GunProp.PROJECTILE_DUMMY_INFO);
        int ammo = data.ammo.get();
        if (info == null || ammo <= 0) {
            return;
        }
        String type = data.get(GunProp.PROJECTILE).getItemId();
        String suffix = type.equals("ultimaratio:mica") ? "-amraam" : "-bomb";
        EntityType.byString(type).ifPresent(entityType -> {
            var projectile = entityType.create(entity.level());
            if (projectile == null) {
                return;
            }
            projectile.tickCount = 1;
            if (projectile instanceof FastThrowableProjectile fast) {
                fast.setSyncedTick(1);
            }
            for (int n = 1; n <= ammo; n++) {
                var bone = instance.getBone("dummy_0_1_" + n + suffix);
                if (bone == null) {
                    continue;
                }
                // same transform as GeoVehicleRenderer's own dummies
                poseStack.pushPose();
                poseStack.mulPoseMatrix(bone.getGlobalTransform(instance));
                var def = bone.definition();
                poseStack.translate(def.pivotX(), def.pivotY(), def.pivotZ());
                var scale = info.getScale();
                poseStack.scale((float) scale.x, (float) scale.y, (float) scale.z);
                poseStack.mulPose(Axis.YP.rotationDegrees(180F));
                var rotate = info.getRotate();
                poseStack.mulPose(new Quaternionf()
                        .rotateZ((float) rotate.z * Mth.DEG_TO_RAD)
                        .rotateX((float) rotate.x * Mth.DEG_TO_RAD)
                        .rotateY((float) rotate.y * Mth.DEG_TO_RAD));
                var offset = info.getOffset();
                this.entityRenderDispatcher.render(projectile, offset.x, offset.y, offset.z, entityYaw, partialTicks,
                        poseStack, buffer, packedLight);
                poseStack.popPose();
            }
        });
    }

    @Override
    protected boolean hasCommands() {
        return false;
    }

    // F135 nozzle, measured on the geo: exit ring ~12 px (0.75 block) behind the turbine pivot, radius ~11 px (0.7 block).
    @Override
    protected float nozzleZ() {
        return 0.75F;
    }

    @Override
    protected float nozzleR() {
        return 0.5F;
    }
}
