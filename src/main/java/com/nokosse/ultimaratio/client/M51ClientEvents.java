package com.nokosse.ultimaratio.client;

import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.init.ModBlocks;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = UltimaRatio.MODID, value = Dist.CLIENT)
public class M51ClientEvents {
    /**
     * Whoever carries an M51 is drawn crouching under it. Only the model is told: the player is not sneaking, so no
     * slowdown, no flying down in creative, and the server knows nothing of it.
     */
    @SubscribeEvent
    public static void drawCrouched(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof Player player && event.getRenderer().getModel() instanceof HumanoidModel<?> model
                && (player.getMainHandItem().is(ModBlocks.M51_ITEM.get()) || player.getOffhandItem().is(ModBlocks.M51_ITEM.get()))) {
            model.crouching = true;
        }
    }
}
