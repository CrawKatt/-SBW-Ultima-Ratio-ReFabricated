package com.nokosse.ultimaratio.init;

import com.atsuishio.superbwarfare.item.container.ContainerBlockItem;
import com.nokosse.ultimaratio.UltimaRatio;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;

public class ModTabs {
    public static final CreativeModeTab MAIN = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            new ResourceLocation(UltimaRatio.MODID, "main"),
            FabricItemGroup.builder()
                    .title(Component.translatable("item_group.ultimaratio.main"))
                    // the CAESAR's crate: drawn with its vehicle icon (UrContainerIcon), like in the tab itself
                    .icon(() -> ContainerBlockItem.createInstance(ModEntities.CAESAR))
                    .displayItems((params, output) -> {
                        ModEntities.VEHICLES.forEach(vehicle -> output.accept(ContainerBlockItem.createInstance(vehicle)));
                        output.accept(ModBlocks.GCS_ITEM);
                        output.accept(ModBlocks.GF300_ITEM);
                        output.accept(ModBlocks.GM400_ITEM);
                        output.accept(ModBlocks.GIRAFFE_1X_ITEM);
                        output.accept(ModBlocks.GO12_ITEM);
                        output.accept(ModBlocks.BH3_ITEM);
                        output.accept(ModBlocks.M51_ITEM);
                    })
                    .build()
    );

    public static void register() {
    }
}
