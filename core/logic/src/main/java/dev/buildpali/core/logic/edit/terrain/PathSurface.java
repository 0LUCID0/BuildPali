package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import dev.buildpali.core.logic.shape.CurveGenerator;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lays a flat path: on the heights of its curve, or on the ground it runs over, in full blocks or smoothed with the
 * material's slabs and stairs.
 */
public final class PathSurface {

    /** How far from the curve, and from the ground a step before, the ground is looked for. */
    public static final int REACH = 64;
    /** Plants this many blocks high go from a path laid on the ground. */
    private static final int PLANTS = 2;

    /** How a path is laid. */
    public static final class Options {
        /** Blocks deep, its surface counted. */
        public int depth = 1;
        /** On the ground instead of the curve's heights. */
        public boolean ground;
        public boolean smooth;
        /** The material at a place, for its slabs and stairs; null where it cannot be told: a full block is laid. */
        public TerrainSlope.Surface surface;
        /** Told how far along the path a place is before {@link #surface} is asked about it. */
        public Places places = (pos, along) -> { };
        /** Run before the ground along the curve is gone over, which is done twice: loads what will be read. */
        public Runnable ahead = () -> { };
    }

    /** Hears where along the path (0 to 1) each place lies. */
    public interface Places {
        void lies(BlockPos3i pos, double along);
    }

    private final Options options;
    private final GroundColumn.Blocks world;
    private final int lowestY, highestY;
    private final BlockForms forms = new BlockForms();
    private final Set<BlockPos3i> taken = new HashSet<BlockPos3i>();
    private final List<TerrainSlope.Write> writes = new ArrayList<TerrainSlope.Write>();

    private PathSurface(Options options, GroundColumn.Blocks world, int lowestY, int highestY) {
        this.options = options;
        this.world = world;
        this.lowestY = lowestY;
        this.highestY = highestY;
    }

    /**
     * The changes that lay {@code columns}, a path along {@code curve}; null when there would be more than {@code limit}
     * (then {@code columns} may be null already).
     * On the ground each of the curve's own points takes the ground nearest to it, and between them the path goes on from
     * the ground a step before, so it climbs a hill instead of meeting its cave.
     */
    public static List<TerrainSlope.Write> plan(List<PathRibbon.Column> columns, CurveGenerator.Curve curve, Options options,
                                                GroundColumn.Blocks world, int lowestY, int highestY, int limit) {
        if (columns == null) return null;
        PathSurface path = new PathSurface(options, world, lowestY, highestY);
        int[] floor = null;
        if (options.ground) {
            options.ahead.run();
            floor = path.walk(curve.samples, curve.points);
            options.ahead.run();
        }
        for (PathRibbon.Column c : columns) {
            if (floor == null) path.lay(c, c.height, c.riseX, c.riseZ, Integer.MAX_VALUE);
            else path.layOnGround(c, floor[c.sample]);
            if (path.writes.size() > limit) return null;
        }
        return path.writes;
    }

    /** The ground's y under each sample, walked from point to point; {@link GroundColumn#NONE} where there is none. */
    private int[] walk(List<double[]> curve, Set<Integer> points) {
        int[] out = new int[curve.size()];
        int y = 0;
        for (int i = 0; i < out.length; i++) {
            double[] p = curve.get(i);
            if (i == 0 || points.contains(i)) y = (int) Math.round(p[1]);
            out[i] = near((int) Math.round(p[0]), y, (int) Math.round(p[2]));
            if (out[i] != GroundColumn.NONE) y = out[i];
        }
        return out;
    }

    private int near(int x, int y, int z) {
        return GroundColumn.near(world, x, y, z, REACH, lowestY, highestY);
    }

    private void layOnGround(PathRibbon.Column c, int floor) {
        int ground = floor == GroundColumn.NONE ? floor : near(c.x, floor, c.z);
        if (ground == GroundColumn.NONE) return;
        for (int up = 1; up <= PLANTS && ground + up <= highestY; up++) {
            Block b = world.at(c.x, ground + up, c.z);
            if (!TerrainFaces.solid(b) || GroundColumn.isGround(b) || GroundColumn.isTree(b)) break;
            add(c, ground + up, null, false);
        }
        if (!options.smooth) {
            lay(c, ground + 1, 0, 0, ground);
            return;
        }
        // the ground round it, a step at most each way: a step of one block becomes two halves, a cliff stays one
        double sum = 0, east = 0, south = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int y = dx == 0 && dz == 0 ? ground : near(c.x + dx, ground, c.z + dz);
                int step = y == GroundColumn.NONE || Math.abs(y - ground) > 1 ? 0 : y - ground;
                sum += step;
                east += dx * step;
                south += dz * step;
            }
        }
        lay(c, ground + 1 + sum / 9, east / 6, south / 6, ground);
    }

    /** One column with its surface at {@code height}; over {@code ground} the gap is filled. */
    private void lay(PathRibbon.Column c, double height, double riseX, double riseZ, int ground) {
        SmoothTop top = SmoothTop.full(height);
        options.places.lies(BlockPos3i.of(c.x, top.y, c.z), c.along);
        Block material = options.smooth && options.surface != null ? options.surface.at(BlockPos3i.of(c.x, top.y, c.z)) : null;
        if (material != null) {
            top = SmoothTop.fit(height, riseX, riseZ, forms.slab(material) != null, forms.stairs(material) != null);
        }
        Block end = material == null || top.form == SmoothTop.Form.FULL ? null : top.of(material, forms);
        // a surface lower than the ground it came from takes the rest of that block away
        for (int y = top.y + 1; y <= ground && ground != Integer.MAX_VALUE; y++) add(c, y, null, false);
        add(c, top.y, end == null ? null : BlockForms.inPlaceOf(end, world.at(c.x, top.y, c.z)), end == null);
        int bottom = top.y - Math.max(1, options.depth) + 1;
        if (ground < top.y) bottom = Math.min(bottom, ground);
        for (int y = top.y - 1; y >= bottom; y--) add(c, y, null, true);
    }

    private void add(PathRibbon.Column c, int y, Block block, boolean surface) {
        if (y < lowestY || y > highestY) return;
        BlockPos3i at = BlockPos3i.of(c.x, y, c.z);
        if (!taken.add(at)) return;
        options.places.lies(at, c.along);
        writes.add(new TerrainSlope.Write(at, block, surface));
    }
}
