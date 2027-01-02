package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

/**
 * The ground under a place: what counts as ground (plants, trees and water do not) and where it is in a column. The
 * slope and path tools and dropping a paste to the ground all ask here.
 */
public final class GroundColumn {

    private GroundColumn() {}

    /** {@link #near}'s answer when the column has no surface within reach. */
    public static final int NONE = Integer.MIN_VALUE;

    /** What is at a place; null counts as air. */
    public interface Blocks {
        Block at(int x, int y, int z);
    }

    /**
     * Whether {@code b} is ground to stand or build on: not air, a fluid, a plant, snow or a small fixture, nor a tree
     * (leaves, upright logs). Floors, slabs, stairs, lying logs and waterlogged solid blocks are ground.
     */
    public static boolean isGround(Block b) {
        if (!TerrainFaces.solid(b)) return false;
        String name = SurfaceSmoothing.name(b);
        int kind = SurfaceSmoothing.dryKind(name);
        if (kind == SurfaceSmoothing.FIXTURE) return isTimber(name) && !isUpright(b);
        if (kind != SurfaceSmoothing.GROUND) return false;
        // a plant or fixture of a mod, or one the names above miss: nothing stands on it
        PlatformBlockInfo game = PlatformBlockInfo.get();
        return game.isSolid(b.getId()) && game.collisionHeight(b.getId()) > 0;
    }

    /** Whether {@code b} is part of a tree: leaves or an upright trunk. */
    static boolean isTree(Block b) {
        String name = SurfaceSmoothing.name(b);
        return name.endsWith("leaves") || isTimber(name) && isUpright(b);
    }

    /** The y of the highest ground at or below {@code fromY}, or {@link #NONE} when there is none down to {@code lowestY}. */
    public static int below(Blocks world, int x, int fromY, int z, int lowestY) {
        for (int y = fromY; y >= lowestY; y--) if (isGround(world.at(x, y, z))) return y;
        return NONE;
    }

    /**
     * The y of the surface (ground without ground on it) nearest {@code y}, the lower of two equally near, at most
     * {@code reach} away and within {@code lowestY..highestY}; {@link #NONE} when there is none.
     */
    public static int near(Blocks world, int x, int y, int z, int reach, int lowestY, int highestY) {
        for (int d = 0; d <= reach; d++) {
            if (isSurface(world, x, y - d, z, lowestY, highestY)) return y - d;
            if (d > 0 && isSurface(world, x, y + d, z, lowestY, highestY)) return y + d;
        }
        return NONE;
    }

    private static boolean isSurface(Blocks world, int x, int y, int z, int lowestY, int highestY) {
        return y >= lowestY && y <= highestY && isGround(world.at(x, y, z))
            && (y == highestY || !isGround(world.at(x, y + 1, z)));
    }

    /** A trunk's block, which also makes floors and beams when it lies on its side. */
    private static boolean isTimber(String name) {
        return name.endsWith("_log") || name.endsWith("_wood") || name.endsWith("_hyphae")
            || name.endsWith("_stem") && !name.equals("melon_stem") && !name.equals("pumpkin_stem")
                && !name.equals("mushroom_stem");
    }

    private static boolean isUpright(Block b) {
        String axis = b.getProperties().get("axis");
        return axis == null || axis.equals("y");
    }
}
