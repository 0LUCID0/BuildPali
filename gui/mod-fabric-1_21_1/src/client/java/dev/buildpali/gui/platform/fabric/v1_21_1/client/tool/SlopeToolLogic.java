package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.terrain.GroundColumn;
import dev.buildpali.core.logic.edit.terrain.TerrainSlope;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Locale;

/**
 * The slope tool's two points and options as the {@code /bp generate slope} line its second click sends, and as the
 * plan its preview draws.
 */
public final class SlopeToolLogic {

    /** Widest slope the panel offers, and flattest bank (blocks out per block of height): the command's own limits. */
    public static final int MAX_WIDTH = 128;
    public static final float MAX_SIDES = 8f;

    private SlopeToolLogic() {}

    /** The ground block a click on {@code clicked} means: the one under a plant or a tree, else the block itself. */
    public static BlockPos point(ClientWorld world, BlockPos clicked) {
        return world == null ? clicked : point((x, y, z) -> at(world, x, y, z), clicked, world.getBottomY());
    }

    static BlockPos point(GroundColumn.Blocks world, BlockPos clicked, int lowestY) {
        int y = GroundColumn.below(world, clicked.getX(), clicked.getY(), clicked.getZ(), lowestY);
        return y == GroundColumn.NONE ? clicked : new BlockPos(clicked.getX(), y, clicked.getZ());
    }

    /** The command that makes the slope the preview shows. */
    public static String command(EditorState f, BlockPos from, BlockPos to) {
        StringBuilder line = new StringBuilder("generate slope ").append(f.slopeWidth);
        if (f.slopeMaterial) line.append(' ').append(CurrentMaterial.get());
        line.append(" points=").append(xyz(from)).append(';').append(xyz(to));
        if (f.slopeSides != 1) line.append(" sides=").append(String.format(Locale.ROOT, "%.1f", f.slopeSides));
        if (!f.slopeFill) line.append(" fill=false");
        if (!f.slopeCut) line.append(" cut=false");
        if (f.slopeSmooth) line.append(" smooth=true");
        return line.toString();
    }

    /** The same options for {@link TerrainSlope#plan}; the surface's pattern is the caller's. */
    public static TerrainSlope.Options options(EditorState f) {
        TerrainSlope.Options o = new TerrainSlope.Options();
        o.sides = Math.round(f.slopeSides * 10) / 10.0;
        o.fill = f.slopeFill;
        o.cut = f.slopeCut;
        o.smooth = f.slopeSmooth;
        return o;
    }

    /** The client's block at a place, as the slope's rules read it. */
    public static dev.buildpali.api.world.Block at(ClientWorld world, int x, int y, int z) {
        return FabricWorldAccess.blockOf(world.getBlockState(new BlockPos(x, y, z)), null);
    }

    public static BlockPos3i pos(BlockPos p) {
        return BlockPos3i.of(p.getX(), p.getY(), p.getZ());
    }

    private static String xyz(BlockPos p) {
        return p.getX() + "," + p.getY() + "," + p.getZ();
    }
}
