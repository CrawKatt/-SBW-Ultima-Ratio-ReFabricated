package com.nokosse.ultimaratio.init;

import com.nokosse.ultimaratio.entity.RealisticRadar;
import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.UltimaRatioConfig;
import com.nokosse.ultimaratio.block.Gf300Block;
import com.nokosse.ultimaratio.block.entity.Gf300BlockEntity;
import com.nokosse.ultimaratio.block.GcsBlock;
import com.nokosse.ultimaratio.block.entity.GcsBlockEntity;
import com.nokosse.ultimaratio.item.DescribedBlockItem;
import com.nokosse.ultimaratio.item.M51MissileItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import team.reborn.energy.api.EnergyStorage;

public class ModBlocks {
    // GF300: 12 rpm, 256 FE/t. GM400: same sector, 6 rpm (its real figure), 512 FE/t, twice the range.
    // Giraffe 1X: 60 rpm (its real figure, 30 in the wider mode), 64 FE/t, short range. The tooltips are built from these (DescribedBlockItem).
    private static final int[] GF300_SIZE = {3, 3, 6}, GF300_CTRL = {1, 0, 3};
    public static final Block GF300 = block("gf300", new Gf300Block(GF300_SIZE, GF300_CTRL,
            Gf300Block.GF300_HITBOX, () -> ModBlocks.GF300_BE, 100, 1, 256, UltimaRatioConfig.GF300_RANGE::get, 1.25,
            RealisticRadar.AIR_LARGE));
    public static final Block GM400 = block("gm400", new Gf300Block(GF300_SIZE, GF300_CTRL,
            Gf300Block.GF300_HITBOX, () -> ModBlocks.GM400_BE, 200, 1, 512, UltimaRatioConfig.GM400_RANGE::get, 1.25 * 1.5,
            RealisticRadar.AIR_LARGE));
    /** 1 x 2 x 1: the console block (block bone) and the antenna on top (radar + bone bones). */
    private static final double[][] GIRAFFE_HITBOX = {{-8, 0, -8, 8, 17, 8}, {-7.5, 17, -6, 7.5, 27.6, 4}};
    public static final Block GIRAFFE_1X = block("giraffe_1x", new Gf300Block(
            new int[]{1, 2, 1}, new int[]{0, 0, 0}, GIRAFFE_HITBOX, () -> ModBlocks.GIRAFFE_1X_BE, 20, 2, 64,
            UltimaRatioConfig.GIRAFFE_1X_RANGE::get, 1.0, RealisticRadar.AIR_ALL));
    public static final Item GIRAFFE_1X_ITEM =
            item("giraffe_1x", new DescribedBlockItem(GIRAFFE_1X, new Item.Properties(), "giraffe_1x", 0));
    public static final Item GM400_ITEM =
            item("gm400", new DescribedBlockItem(GM400, new Item.Properties(), "gm400", 0));
    public static final Item GF300_ITEM =
            item("gf300", new DescribedBlockItem(GF300, new Item.Properties(), "gf300", 0));
    public static final Item M51_ITEM = item("m51_missile", new M51MissileItem());
    public static final Item BH3_ITEM = item("bh3", new com.nokosse.ultimaratio.item.Bh3Item());
    public static final Item GO12_ITEM = item("go12", new com.nokosse.ultimaratio.item.Go12Item());
    public static final Block GCS = block("gcs", new GcsBlock());
    public static final Item GCS_ITEM =
            item("gcs", new DescribedBlockItem(GCS, new Item.Properties().stacksTo(1), "gcs", 3));
    public static final BlockEntityType<GcsBlockEntity> GCS_BE = blockEntity("gcs", BlockEntityType.Builder.of(GcsBlockEntity::new, GCS).build(null));
    public static final BlockEntityType<Gf300BlockEntity> GF300_BE = blockEntity("gf300", BlockEntityType.Builder.of((p, s) -> new Gf300BlockEntity(ModBlocks.GF300_BE, p, s), GF300).build(null));
    public static final BlockEntityType<Gf300BlockEntity> GM400_BE = blockEntity("gm400", BlockEntityType.Builder.of((p, s) -> new Gf300BlockEntity(ModBlocks.GM400_BE, p, s), GM400).build(null));
    public static final BlockEntityType<Gf300BlockEntity> GIRAFFE_1X_BE = blockEntity("giraffe_1x", BlockEntityType.Builder.of((p, s) -> new Gf300BlockEntity(ModBlocks.GIRAFFE_1X_BE, p, s), GIRAFFE_1X).build(null));

    private static Block block(String name, Block block) {
        return Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation(UltimaRatio.MODID, name), block);
    }

    private static Item item(String name, Item item) {
        return Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(UltimaRatio.MODID, name), item);
    }

    private static <T extends BlockEntity> BlockEntityType<T> blockEntity(String name, BlockEntityType<T> type) {
        return Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(UltimaRatio.MODID, name), type);
    }

    public static void register() {
        EnergyStorage.SIDED.registerForBlockEntity(GcsBlockEntity::getEnergyStorage, GCS_BE);
        EnergyStorage.SIDED.registerForBlockEntity(Gf300BlockEntity::getEnergyStorage, GF300_BE);
        EnergyStorage.SIDED.registerForBlockEntity(Gf300BlockEntity::getEnergyStorage, GM400_BE);
        EnergyStorage.SIDED.registerForBlockEntity(Gf300BlockEntity::getEnergyStorage, GIRAFFE_1X_BE);
    }
}
