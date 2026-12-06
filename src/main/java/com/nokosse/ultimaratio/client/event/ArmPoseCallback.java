package com.nokosse.ultimaratio.client.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Arm poses chosen by the held item. GET: the pose a player holds a stack with, asked where the renderer would fall
 * back to {@link HumanoidModel.ArmPose#ITEM} (null keeps it). APPLY: after vanilla posed the arm, for the pose it holds.
 */
public interface ArmPoseCallback {
    Event<Get> GET = EventFactory.createArrayBacked(Get.class, listeners -> (entity, hand, stack) -> {
        for (Get listener : listeners) {
            HumanoidModel.ArmPose pose = listener.getArmPose(entity, hand, stack);
            if (pose != null) {
                return pose;
            }
        }
        return null;
    });

    Event<Apply> APPLY = EventFactory.createArrayBacked(Apply.class, listeners -> (pose, model, entity, arm) -> {
        for (Apply listener : listeners) {
            listener.applyArmPose(pose, model, entity, arm);
        }
    });

    interface Get {
        @Nullable
        HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack);
    }

    interface Apply {
        void applyArmPose(HumanoidModel.ArmPose pose, HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm);
    }
}
