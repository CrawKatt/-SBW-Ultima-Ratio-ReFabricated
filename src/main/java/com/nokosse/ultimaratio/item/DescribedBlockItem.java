package com.nokosse.ultimaratio.item;

import com.nokosse.ultimaratio.block.Gf300Block;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A block item whose tooltip explains how to use the block: lines des.ultimaratio.&lt;id&gt;.1 to .lines. A radar
 * (Gf300Block) lists its figures instead, read from the block so they always match it.
 */
public class DescribedBlockItem extends BlockItem {
    private final String key;
    private final int lines;

    public DescribedBlockItem(Block block, Properties properties, String id, int lines) {
        super(block, properties);
        this.key = "des.ultimaratio." + id + ".";
        this.lines = lines;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        if (this.getBlock() instanceof Gf300Block r) {
            tooltip.add(Component.translatable("des.ultimaratio.radar.size", r.sizeX, r.sizeY, r.sizeZ).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("des.ultimaratio.radar.range", (int) Math.round(r.range.get())).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("des.ultimaratio.radar.drain", r.energyCost).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("des.ultimaratio.radar.rpm", 1200 / r.cycleTicks).withStyle(ChatFormatting.GRAY));
        }
        for (int i = 1; i <= this.lines; i++) {
            tooltip.add(Component.translatable(this.key + i).withStyle(ChatFormatting.GRAY));
        }
    }
}
