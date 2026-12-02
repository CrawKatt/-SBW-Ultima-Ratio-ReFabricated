package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.entity.vehicle.DroneEntity;
import com.atsuishio.superbwarfare.init.ModItems;
import com.atsuishio.superbwarfare.init.ModTags;
import com.atsuishio.superbwarfare.item.misc.MonitorItem;
import com.nokosse.ultimaratio.init.ModBlocks;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * Black Hornet 3 nano UAV: SBW's drone (flown with SBW's monitor), recon only. Nothing can be hung under it,
 * and shift + empty hand / crowbar gives back the BH3, not SBW's drone.
 */
public class Bh3Entity extends DroneEntity {
    public Bh3Entity(EntityType<? extends Bh3Entity> type, Level level) {
        super(type, level);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getMainHandItem();
        if (stack.is(ModItems.MONITOR.get())) return super.interact(player, hand); // link / unlink
        if (player.isShiftKeyDown() && (stack.isEmpty() || stack.is(ModTags.Items.TOOLS_CROWBAR))) {
            ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(ModBlocks.BH3_ITEM.get()));
            String uuid = getStringUUID();
            for (ItemStack it : player.getInventory().items) {
                if (it.is(ModItems.MONITOR.get()) && uuid.equals(it.getOrCreateTag().getString(MonitorItem.LINKED_DRONE))) {
                    MonitorItem.disLink(it, player);
                }
            }
            if (!level().isClientSide()) discard();
        }
        // any other item: no attachment (no grenades, C4, mortar shells...)
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    public float getEngineSoundVolume() {
        // the real one is near silent: vanilla attenuation reaches 16 blocks, so fade it out by hand at 5
        if (!level().isClientSide()) return super.getEngineSoundVolume();
        double d = com.nokosse.ultimaratio.client.renderer.Bh3Renderer.cameraDistance(this);
        return super.getEngineSoundVolume() * (float) Math.max(0, 1 - d / HEARING_RANGE);
    }

    public static final double HEARING_RANGE = 5;

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(ModBlocks.BH3_ITEM.get());
    }
}
