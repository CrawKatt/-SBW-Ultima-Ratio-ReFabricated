package com.nokosse.ultimaratio.item;

import com.atsuishio.superbwarfare.item.misc.AbstractDeployerItem;
import com.nokosse.ultimaratio.UltimaRatioConfig;
import com.nokosse.ultimaratio.client.Go12ItemClient;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import com.nokosse.ultimaratio.entity.Go12Entity;
import com.nokosse.ultimaratio.init.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/** Sets the GO12 down where it is used, like SBW's mortar deployer; it carries the radar's energy and switch. */
public class Go12Item extends AbstractDeployerItem {
    public Go12Item() {
        super(new Properties().stacksTo(1).rarity(Rarity.RARE));
    }

    @Override
    public @NotNull Entity spawnDeployedEntity(@NotNull Level level, @NotNull Player player) {
        Go12Entity radar = new Go12Entity(ModEntities.GO12.get(), level);
        radar.setYRot(player.getYRot());
        radar.setOwner(player.getUUID());
        ItemStack stack = player.getMainHandItem().is(this) ? player.getMainHandItem() : player.getOffhandItem();
        radar.restoreFrom(stack);
        return radar;
    }

    /** In the hand: the folded radar (Go12ItemClient). */
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return Go12ItemClient.renderer();
            }
        });
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltip,
                                @NotNull TooltipFlag flag) {
        tooltip.add(Component.translatable("des.ultimaratio.radar.range", (int) Math.round(UltimaRatioConfig.GO12_RANGE.get()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("des.ultimaratio.radar.drain", Go12Entity.ENERGY_COST).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("des.ultimaratio.radar.rpm", 1200 / Go12Entity.CYCLE_TICKS).withStyle(ChatFormatting.GRAY));
        if (stack.getTag() != null && stack.getTag().contains(Go12Entity.TAG_ENERGY)) {
            tooltip.add(Component.translatable("des.ultimaratio.go12.energy", stack.getTag().getInt(Go12Entity.TAG_ENERGY))
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("des.ultimaratio.go12.use").withStyle(ChatFormatting.GRAY));
    }
}
