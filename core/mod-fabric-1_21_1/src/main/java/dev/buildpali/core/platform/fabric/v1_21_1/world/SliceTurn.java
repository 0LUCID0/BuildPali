package dev.buildpali.core.platform.fabric.v1_21_1.world;

import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.FlipAxis;
import dev.buildpali.core.platform.fabric.v1_21_1.mixin.StairsBlockInvoker;
import net.minecraft.block.BlockState;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.StairShape;
import net.minecraft.fluid.FluidState;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;

import java.util.function.Function;

/**
 * Mirrors a symmetry image's blocks before turning them with its slice, for both the edit and its ghost.
 * Blocks with sixteen directions (standing signs, banners, heads) take the nearest one, stairs also turn by an eighth of a
 * circle (straight ones become corners and corners straight), all others only by whole quarters.
 *
 * @param sixteenths the turn clockwise from above, to the nearest sixteenth of a circle
 * @param exact      whether the slice is a whole number of eighths of a circle away
 */
public record SliceTurn(int sixteenths, boolean exact, boolean flipX, boolean flipY, boolean flipZ) {

    public SliceTurn(int sixteenths, boolean exact) {
        this(sixteenths, exact, false, false, false);
    }

    public static final SliceTurn NONE = new SliceTurn(0, true);

    /** The turn of slice number {@code slice} of {@code slices}. */
    public static SliceTurn of(int slice, int slices) {
        return NONE.inSlice(slice, slices);
    }

    public SliceTurn mirrored(FlipAxis axis) {
        return new SliceTurn(sixteenths, exact, flipX ^ (axis == FlipAxis.X),
            flipY ^ (axis == FlipAxis.Y), flipZ ^ (axis == FlipAxis.Z));
    }

    public SliceTurn inSlice(int slice, int slices) {
        int sixteenths = Math.floorMod(Math.round(16f * slice / slices), 16);
        return sixteenths == 0 ? this : new SliceTurn(sixteenths, slice * 8 % slices == 0, flipX, flipY, flipZ);
    }

    public boolean quarters() {
        return exact && sixteenths % 4 == 0;
    }

    /** Whether straight stairs become corners. */
    public boolean diagonal() {
        return exact && sixteenths % 4 == 2;
    }

    public BlockState turn(BlockState state) {
        if (this == NONE || state.getProperties().isEmpty()) return state;
        if (flipX) state = MinecraftStateTransformer.mirror(state, FlipAxis.X);
        if (flipY) state = MinecraftStateTransformer.mirror(state, FlipAxis.Y);
        if (flipZ) state = MinecraftStateTransformer.mirror(state, FlipAxis.Z);
        if (sixteenths == 0) return state;
        if (state.contains(Properties.ROTATION)) {
            return state.with(Properties.ROTATION, (state.get(Properties.ROTATION) + sixteenths) % 16);
        }
        if (!exact) return state;
        BlockState turned = state.rotate(BlockRotation.values()[sixteenths / 4]);   // NONE, 90, 180, 270 clockwise
        if (!diagonal() || !(state.getBlock() instanceof StairsBlock)) return turned;
        Direction facing = turned.get(StairsBlock.FACING);
        return switch (turned.get(StairsBlock.SHAPE)) {
            case STRAIGHT -> turned.with(StairsBlock.SHAPE, StairShape.OUTER_RIGHT);   // high where it faced and to the right of it
            case OUTER_RIGHT, INNER_RIGHT -> straight(turned, facing.rotateYClockwise());
            case OUTER_LEFT, INNER_LEFT -> straight(turned, facing);
        };
    }

    private static BlockState straight(BlockState stairs, Direction facing) {
        return stairs.with(StairsBlock.FACING, facing).with(StairsBlock.SHAPE, StairShape.STRAIGHT);
    }

    /** Whether {@code state} is a corner {@link #turn} made, whose shape depends on the stairs beside it ({@link #beside}). */
    public static boolean isCorner(BlockState state) {
        return state.getBlock() instanceof StairsBlock && state.get(StairsBlock.SHAPE) == StairShape.OUTER_RIGHT;
    }

    /**
     * The corner {@code corner} made by {@link #turn}, as the game shapes it from the stairs beside it, while that still is
     * a corner high towards the same side: then a neighbour's change leaves it as it is. Else {@code corner} itself.
     */
    public static BlockState beside(BlockState corner, BlockPos pos, Function<BlockPos, BlockState> world) {
        BlockView view = new BlockView() {
            @Override public BlockState getBlockState(BlockPos p) { return world.apply(p); }
            @Override public FluidState getFluidState(BlockPos p) { return world.apply(p).getFluidState(); }
            @Override public BlockEntity getBlockEntity(BlockPos p) { return null; }
            @Override public int getHeight() { return 4096; }
            @Override public int getBottomY() { return -2048; }
        };
        Direction facing = corner.get(StairsBlock.FACING);
        BlockState one = straight(corner, facing), other = straight(corner, facing.rotateYClockwise());
        StairShape shape = StairsBlockInvoker.buildpali$shape(one, view, pos);
        if (shape == StairShape.OUTER_RIGHT || shape == StairShape.INNER_RIGHT) return one.with(StairsBlock.SHAPE, shape);
        shape = StairsBlockInvoker.buildpali$shape(other, view, pos);
        if (shape == StairShape.OUTER_LEFT || shape == StairShape.INNER_LEFT) return other.with(StairsBlock.SHAPE, shape);
        return corner;
    }
}
