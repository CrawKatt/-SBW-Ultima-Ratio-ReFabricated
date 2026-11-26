package com.nokosse.ultimaratio.block;

import com.atsuishio.superbwarfare.block.FuMO25Block;
import com.mojang.serialization.MapCodec;
import com.atsuishio.superbwarfare.tools.SeekTool;
import com.nokosse.ultimaratio.block.entity.Gf300BlockEntity;
import com.nokosse.ultimaratio.entity.RealisticRadar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * A multiblock radar that works like the FuMO-25: the GF300 (3 wide x 3 high x 6 long), and the GM400 and Giraffe 1X
 * with their own size, hitbox and radar figures (see ModBlocks). Every cell is this block; CX/CY/CZ give its place in
 * the template (the model's origin is at the middle of the template's footprint). The model looks NORTH (the model's
 * -z) when FACING = NORTH.
 */
public class Gf300Block extends BaseEntityBlock {
    // one block class, several radars: the codec hands back this very block
    private final MapCodec<Gf300Block> codec = MapCodec.unit(() -> this);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty POWERED = FuMO25Block.POWERED;
    public static final IntegerProperty CX = IntegerProperty.create("cx", 0, 2);
    public static final IntegerProperty CY = IntegerProperty.create("cy", 0, 2);
    public static final IntegerProperty CZ = IntegerProperty.create("cz", 0, 5);

    // the cx/cy/cz ranges above cap the template at 3 x 3 x 6
    public final int sizeX, sizeY, sizeZ, ctrlX, ctrlY, ctrlZ;

    /** The "hitbox" bone of gf300.geo.json (1/16 block; model origin = between the 3rd and 4th cell of the length). */
    public static final double[][] GF300_HITBOX = {
            {-21, 0, -48.125, 21, 35, 49.875},
            {-6, 5, -52.125, 6, 20, -48.125},
    };

    private final double[][] hitbox;
    private final Supplier<BlockEntityType<Gf300BlockEntity>> beType;
    /** Radar figures read by Gf300BlockEntity: ticks per turn, FE/t in the default mode, vehicle range, living range multiplier. */
    public final int cycleTicks;
    /** Turn time multiplier in the wider mode (Giraffe 1X: 2, its long-range mode turns slower). */
    public final int wideSlowdown;
    public final int energyCost;
    public final Supplier<Double> range;
    public final double livingMult;
    /** What it sees with realisticRadar on. */
    public final RealisticRadar kind;

    private final VoxelShape[] collisions;
    private final VoxelShape[] outlines;

    /** size / ctrl = {x, y, z}: the template in cells and the controller cell in it. */
    public Gf300Block(int[] size, int[] ctrl, double[][] hitbox, Supplier<BlockEntityType<Gf300BlockEntity>> beType,
                      int cycleTicks, int wideSlowdown, int energyCost, Supplier<Double> range, double livingMult,
                      RealisticRadar kind) {
        super(Properties.of().sound(SoundType.METAL).strength(3.0F).noOcclusion().pushReaction(PushReaction.BLOCK)
                .isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false));
        this.sizeX = size[0]; this.sizeY = size[1]; this.sizeZ = size[2];
        this.ctrlX = ctrl[0]; this.ctrlY = ctrl[1]; this.ctrlZ = ctrl[2];
        this.collisions = new VoxelShape[sizeX * sizeY * sizeZ * 4];
        this.outlines = new VoxelShape[sizeX * sizeY * sizeZ * 4];
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false)
                .setValue(CX, ctrlX).setValue(CY, ctrlY).setValue(CZ, ctrlZ));
        this.hitbox = hitbox;
        this.beType = beType;
        this.cycleTicks = cycleTicks;
        this.wideSlowdown = wideSlowdown;
        this.energyCost = energyCost;
        this.range = range;
        this.livingMult = livingMult;
        this.kind = kind;
    }

    // --- template ----------------------------------------------------------------------------------------------

    /** Local offset (dx = sideways, dz = along the model) turned to the world. */
    private static double worldX(Direction f, double dx, double dz) {
        return switch (f) {
            case WEST -> dz;
            case SOUTH -> -dx;
            case EAST -> -dz;
            default -> dx;
        };
    }

    private static double worldZ(Direction f, double dx, double dz) {
        return switch (f) {
            case WEST -> -dx;
            case SOUTH -> -dz;
            case EAST -> dx;
            default -> dz;
        };
    }

    private static BlockPos shift(BlockPos base, Direction f, int dx, int dy, int dz) {
        return base.offset((int) worldX(f, dx, dz), dy, (int) worldZ(f, dx, dz));
    }

    public static boolean isController(BlockState state) {
        return state.getBlock() instanceof Gf300Block b && state.getValue(CX) == b.ctrlX && state.getValue(CY) == b.ctrlY
                && state.getValue(CZ) == b.ctrlZ;
    }

    public static BlockPos controllerPos(BlockPos pos, BlockState state) {
        Gf300Block b = (Gf300Block) state.getBlock();
        return shift(pos, state.getValue(FACING), b.ctrlX - state.getValue(CX), b.ctrlY - state.getValue(CY),
                b.ctrlZ - state.getValue(CZ));
    }

    private interface CellVisitor {
        void visit(BlockPos pos, BlockState state);
    }

    private void forEachCell(BlockPos ctrl, BlockState any, CellVisitor visitor) {
        Direction f = any.getValue(FACING);
        for (int cx = 0; cx < sizeX; cx++) {
            for (int cy = 0; cy < sizeY; cy++) {
                for (int cz = 0; cz < sizeZ; cz++) {
                    BlockPos p = shift(ctrl, f, cx - ctrlX, cy - ctrlY, cz - ctrlZ);
                    visitor.visit(p, any.setValue(CX, cx).setValue(CY, cy).setValue(CZ, cz));
                }
            }
        }
    }

    // --- placing / breaking ------------------------------------------------------------------------------------

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState base = this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
        Level level = ctx.getLevel();
        BlockPos ctrl = ctx.getClickedPos();
        boolean[] free = {true};
        forEachCell(ctrl, base, (p, s) -> {
            if (level.isOutsideBuildHeight(p) || (!p.equals(ctrl) && !level.getBlockState(p).canBeReplaced())) {
                free[0] = false;
            }
        });
        return free[0] ? base : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) return;
        forEachCell(pos, state, (p, s) -> {
            if (!p.equals(pos)) level.setBlock(p, s, Block.UPDATE_ALL);
        });
        if (placer != null && level.getBlockEntity(pos) instanceof Gf300BlockEntity be) {
            be.setOwnerUUID(placer.getUUID());
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            BlockPos ctrl = controllerPos(pos, state);
            forEachCell(ctrl, state, (p, s) -> {
                if (!p.equals(pos) && level.getBlockState(p).is(this)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            });
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    // --- interaction -------------------------------------------------------------------------------------------

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return codec;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(controllerPos(pos, state)) instanceof Gf300BlockEntity be) {
            var uuid = be.getOwnerUUID();
            if (uuid != null && !uuid.equals(player.getUUID())) {
                Player owner = level.getPlayerByUUID(uuid);
                if (owner != null && !SeekTool.IS_FRIENDLY.test(owner, player)) return InteractionResult.FAIL;
            }
            player.openMenu(be);
        }
        return InteractionResult.CONSUME;
    }

    // --- shapes: the "hitbox" bone's; collision cut per cell, outline = the whole hitbox -----------------------

    /** Union of the hitbox cuboids seen from the cell, turned to the world; clamp = cut to the cell. */
    private VoxelShape hitboxShape(Direction f, int cx, int cy, int cz, boolean clamp) {
        VoxelShape shape = Shapes.empty();
        for (double[] b : hitbox) {
            // local coordinates from the cell's min corner, in blocks
            double ox = cx - sizeX / 2.0, oz = cz - sizeZ / 2.0;
            double x0 = b[0] / 16 - ox, x1 = b[3] / 16 - ox;
            double y0 = b[1] / 16 - cy, y1 = b[4] / 16 - cy;
            double z0 = b[2] / 16 - oz, z1 = b[5] / 16 - oz;
            if (clamp) {
                x0 = Math.max(x0, 0); y0 = Math.max(y0, 0); z0 = Math.max(z0, 0);
                x1 = Math.min(x1, 1); y1 = Math.min(y1, 1); z1 = Math.min(z1, 1);
                if (x0 >= x1 || y0 >= y1 || z0 >= z1) continue;
            }
            // turned around the cell's centre
            double ax = worldX(f, x0 - 0.5, z0 - 0.5) + 0.5, bx = worldX(f, x1 - 0.5, z1 - 0.5) + 0.5;
            double az = worldZ(f, x0 - 0.5, z0 - 0.5) + 0.5, bz = worldZ(f, x1 - 0.5, z1 - 0.5) + 0.5;
            shape = Shapes.or(shape, Shapes.box(Math.min(ax, bx), y0, Math.min(az, bz),
                    Math.max(ax, bx), y1, Math.max(az, bz)));
        }
        return shape;
    }

    private VoxelShape cached(VoxelShape[] cache, BlockState state, boolean clamp) {
        Direction f = state.getValue(FACING);
        int cx = state.getValue(CX), cy = state.getValue(CY), cz = state.getValue(CZ);
        // the state table holds cells past a smaller template (Giraffe 1X): they are never placed
        if (cx >= sizeX || cy >= sizeY || cz >= sizeZ) return Shapes.empty();
        int i = ((f.get2DDataValue() * sizeX + cx) * sizeY + cy) * sizeZ + cz;
        if (cache[i] == null) cache[i] = hitboxShape(f, cx, cy, cz, clamp);
        return cache[i];
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return cached(collisions, state, true);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return cached(outlines, state, false);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return isController(state) ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.INVISIBLE;
    }

    // --- block entity ------------------------------------------------------------------------------------------

    /** Block entities on the ground layer: the whole footprint takes energy and hands it to the controller. */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(CY) == 0 ? beType.get().create(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                         BlockEntityType<T> type) {
        if (level.isClientSide || !isController(state)) return null;
        return createTickerHelper(type, beType.get(), Gf300BlockEntity::serverTick);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, CX, CY, CZ);
    }
}
