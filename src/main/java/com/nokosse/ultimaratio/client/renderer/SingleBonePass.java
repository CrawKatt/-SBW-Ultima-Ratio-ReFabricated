package com.nokosse.ultimaratio.client.renderer;

import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BakedModelInstance;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

public final class SingleBonePass {
    private SingleBonePass() {
    }

    public static void render(BakedModelInstance instance, PoseStack poseStack, int index, VertexConsumer consumer,
                              int light, int overlay, float red, float green, float blue, float alpha,
                              boolean cubePass, boolean polyPass) {
        poseStack.pushPose();
        BoneState bone = instance.getBone(index);
        Matrix4f parent = instance.getGlobalTransform(bone == null ? -1 : bone.parentIndex());
        poseStack.last().pose().mul(parent);
        poseStack.last().normal().mul(normal(parent));
        instance.baseModel().renderBone(instance, index, poseStack, consumer, light, overlay, red, green, blue, alpha,
                cubePass, polyPass);
        poseStack.popPose();
    }

    private static Matrix3f normal(Matrix4f transform) {
        Matrix3f normal = new Matrix3f(transform);
        float determinant = normal.determinant();
        if (!Float.isFinite(determinant) || determinant == 0F) {
            return normal.identity();
        }
        normal.invert().transpose();
        return normal.isFinite() ? normal : normal.identity();
    }
}
