package com.nokosse.ultimaratio.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The M51 as an item: carried in both arms (M51ItemClient), and the ammunition the Triomphant loads into its tubes. */
public class M51MissileItem extends Item {
    public M51MissileItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("des.ultimaratio.m51_missile.1").withStyle(ChatFormatting.GRAY));
    }
}
