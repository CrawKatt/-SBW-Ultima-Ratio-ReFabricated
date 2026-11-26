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
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(BuiltInRegistries.BLOCK, UltimaRatio.MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(BuiltInRegistries.ITEM, UltimaRatio.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, UltimaRatio.MODID);

    // GF300: 12 rpm, 256 FE/t. GM400: same sector, 6 rpm (its real figure), 512 FE/t, twice the range.
    // Giraffe 1X: 60 rpm (its real figure, 30 in the wider mode), 64 FE/t, short range. The tooltips are built from these (DescribedBlockItem).
    private static final int[] GF300_SIZE = {3, 3, 6}, GF300_CTRL = {1, 0, 3};
    public static final DeferredHolder<Block, Block> GF300 = BLOCKS.register("gf300", () -> new Gf300Block(GF300_SIZE, GF300_CTRL,
            Gf300Block.GF300_HITBOX, () -> ModBlocks.GF300_BE.get(), 100, 1, 256, UltimaRatioConfig.GF300_RANGE::get, 1.25,
            RealisticRadar.AIR_LARGE));
    public static final DeferredHolder<Block, Block> GM400 = BLOCKS.register("gm400", () -> new Gf300Block(GF300_SIZE, GF300_CTRL,
            Gf300Block.GF300_HITBOX, () -> ModBlocks.GM400_BE.get(), 200, 1, 512, UltimaRatioConfig.GM400_RANGE::get, 1.25 * 1.5,
            RealisticRadar.AIR_LARGE));
    /** 1 x 2 x 1: the console block (block bone) and the antenna on top (radar + bone bones). */
    private static final double[][] GIRAFFE_HITBOX = {{-8, 0, -8, 8, 17, 8}, {-7.5, 17, -6, 7.5, 27.6, 4}};
    public static final DeferredHolder<Block, Block> GIRAFFE_1X = BLOCKS.register("giraffe_1x", () -> new Gf300Block(
            new int[]{1, 2, 1}, new int[]{0, 0, 0}, GIRAFFE_HITBOX, () -> ModBlocks.GIRAFFE_1X_BE.get(), 20, 2, 64,
            UltimaRatioConfig.GIRAFFE_1X_RANGE::get, 1.0, RealisticRadar.AIR_ALL));
    public static final DeferredHolder<Item, Item> GIRAFFE_1X_ITEM =
            ITEMS.register("giraffe_1x", () -> new DescribedBlockItem(GIRAFFE_1X.get(), new Item.Properties(), "giraffe_1x", 0));
    public static final DeferredHolder<Item, Item> GM400_ITEM =
            ITEMS.register("gm400", () -> new DescribedBlockItem(GM400.get(), new Item.Properties(), "gm400", 0));
    public static final DeferredHolder<Item, Item> GF300_ITEM =
            ITEMS.register("gf300", () -> new DescribedBlockItem(GF300.get(), new Item.Properties(), "gf300", 0));
    public static final DeferredHolder<Item, Item> M51_ITEM = ITEMS.register("m51_missile", M51MissileItem::new);
    public static final DeferredHolder<Item, Item> GO12_ITEM = ITEMS.register("go12", com.nokosse.ultimaratio.item.Go12Item::new);
    public static final DeferredHolder<Block, Block> GCS =BLOCKS.register("gcs", GcsBlock::new);
    public static final DeferredHolder<Item, Item> GCS_ITEM =
            ITEMS.register("gcs", () -> new DescribedBlockItem(GCS.get(), new Item.Properties().stacksTo(1), "gcs", 3));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GcsBlockEntity>> GCS_BE = BLOCK_ENTITIES.register("gcs",
            () -> BlockEntityType.Builder.of(GcsBlockEntity::new, GCS.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Gf300BlockEntity>> GF300_BE = BLOCK_ENTITIES.register("gf300",
            () -> BlockEntityType.Builder.of((p, s) -> new Gf300BlockEntity(ModBlocks.GF300_BE.get(), p, s), GF300.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Gf300BlockEntity>> GM400_BE = BLOCK_ENTITIES.register("gm400",
            () -> BlockEntityType.Builder.of((p, s) -> new Gf300BlockEntity(ModBlocks.GM400_BE.get(), p, s), GM400.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Gf300BlockEntity>> GIRAFFE_1X_BE = BLOCK_ENTITIES.register("giraffe_1x",
            () -> BlockEntityType.Builder.of((p, s) -> new Gf300BlockEntity(ModBlocks.GIRAFFE_1X_BE.get(), p, s), GIRAFFE_1X.get()).build(null));

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
    }
}
