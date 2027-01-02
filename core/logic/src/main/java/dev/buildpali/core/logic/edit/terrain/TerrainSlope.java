package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Makes a slope between two points: fills the ground that lies below it and cuts what stands above, with banks beside
 * it, and covers it with the ground's own layers or a given surface.
 *
 * <p>Parts:
 * <ul>
 *   <li>columns on the slope ({@link SlopePlane}), each brought to the surface's height ({@link SmoothTop})</li>
 *   <li>banks: from the slope's edge outwards, column by column, until they meet the ground</li>
 *   <li>layers: a raised or lowered column keeps its own top blocks (grass over dirt), as the smooth tool does</li>
 * </ul>
 */
public final class TerrainSlope {

    /** Ground is looked for this far above and below the slope; a bank reaches no farther from it in height. */
    public static final int REACH = 64;
    /** Ground hanging this close over the slope is cut too, so one can walk there. */
    private static final int HEADROOM = 3;
    /** Columns of the box around a slope at most: two far points ask for more than can be looked through. */
    private static final long MAX_COLUMNS = 4_000_000;
    private static final int LAYERS = SurfaceSmoothing.LAYER_DEPTH;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /** What to make of the ground. */
    public static final class Options {
        /** Blocks a bank runs out per block of height: 0 for upright sides, 1 for 45 degrees. */
        public double sides = 1;
        public boolean fill = true;
        public boolean cut = true;
        /** End columns in slabs and stairs where the surface's material has them. */
        public boolean smooth;
        /** The surface's block at a place, or null for the ground's own. */
        public Surface surface;
    }

    /** A given surface. */
    public interface Surface {
        /** The block at a place; null when it is only known once every cell is (then full blocks are laid). */
        Block at(BlockPos3i pos);
    }

    /** One change. */
    public static final class Write {
        public final BlockPos3i pos;
        /** The block to set, null for air. */
        public final Block block;
        /** Whether the surface's own pattern decides this cell instead of {@link #block}. */
        public final boolean surface;

        public Write(BlockPos3i pos, Block block, boolean surface) {
            this.pos = pos;
            this.block = block;
            this.surface = surface;
        }
    }

    private final SlopePlane plane;
    private final Options options;
    private final GroundColumn.Blocks world;
    private final int lowestY, highestY, limit;
    private final BlockForms forms = new BlockForms();
    private final List<Write> writes = new ArrayList<Write>();
    private final Block[] startLayers;

    private TerrainSlope(SlopePlane plane, BlockPos3i from, Options options, GroundColumn.Blocks world,
                         int lowestY, int highestY, int limit) {
        this.plane = plane;
        this.options = options;
        this.world = world;
        this.lowestY = lowestY;
        this.highestY = highestY;
        this.limit = limit;
        Block[] start = layers(from.getX(), from.getY(), from.getZ(), null);
        this.startLayers = start != null ? start : filled(new SimpleBlock("minecraft:stone"));
    }

    /**
     * The changes that make the slope, from the world as it is; null when there would be more than {@code limit}.
     *
     * @param lowestY  the world's lowest y, {@code highestY} its highest
     */
    public static List<Write> plan(BlockPos3i from, BlockPos3i to, int width, Options options, GroundColumn.Blocks world,
                                   int lowestY, int highestY, int limit) {
        SlopePlane plane = new SlopePlane(from, to, width);
        TerrainSlope slope = new TerrainSlope(plane, from, options, world, lowestY, highestY, limit);
        return slope.run() ? slope.writes : null;
    }

    /** Whether {@link #plan} looks for such a slope at all: the box around it has not too many columns. */
    public static boolean fits(BlockPos3i from, BlockPos3i to, int width) {
        return fits(new SlopePlane(from, to, width).columns());
    }

    private static boolean fits(int[] box) {
        return ((long) box[2] - box[0] + 1) * ((long) box[3] - box[1] + 1) <= MAX_COLUMNS;
    }

    private boolean run() {
        int[] box = plane.columns();
        if (!fits(box)) return false;
        List<int[]> edge = new ArrayList<int[]>();
        Set<Long> seen = new HashSet<Long>();
        for (int x = box[0]; x <= box[2]; x++) {
            for (int z = box[1]; z <= box[3]; z++) {
                if (plane.beyond(x, z) > 0) continue;
                seen.add(PathRibbon.key(x, z));
                edge.add(new int[] {x, z});
                onSlope(x, z);
                if (writes.size() > limit) return false;
            }
        }
        if (options.sides <= 0) return true;
        // a bank goes on only from a column that had to change, so it ends where it meets the ground
        while (!edge.isEmpty()) {
            List<int[]> next = new ArrayList<int[]>();
            for (int[] c : edge) {
                for (int[] d : SIDES) {
                    int x = c[0] + d[0], z = c[1] + d[1];
                    if (!seen.add(PathRibbon.key(x, z))) continue;
                    if (onBank(x, z)) next.add(new int[] {x, z});
                    if (writes.size() > limit) return false;
                }
            }
            edge = next;
        }
        return true;
    }

    private void onSlope(int x, int z) {
        double height = plane.top(x, z);
        SmoothTop top = SmoothTop.full(height);
        int ground = ground(x, top.y, z);
        Block[] layers = ground < lowestY ? startLayers : layers(x, ground, z, startLayers);
        if (options.smooth) {
            Block material = options.surface == null ? layers[0] : options.surface.at(BlockPos3i.of(x, top.y, z));
            if (material != null) {
                top = SmoothTop.fit(height, plane.riseX(), plane.riseZ(), forms.slab(material) != null, forms.stairs(material) != null);
                if (top.form != SmoothTop.Form.FULL) {
                    ground = ground(x, top.y, z);
                    shape(x, z, top.y, ground, layers, top.of(material, forms));
                    return;
                }
                ground = ground(x, top.y, z);
            }
        }
        shape(x, z, top.y, ground, layers, null);
    }

    /** Brings a column on the slope to {@code top}; {@code end} is its slab or stairs, null for a full block. */
    private void shape(int x, int z, int top, int ground, Block[] layers, Block end) {
        if (ground > top ? !options.cut : ground < top && !options.fill) return;
        boolean own = options.surface == null && end == null;
        if (own && ground == top) return;
        if (ground > top) clear(x, z, top, ground);
        else clearPlants(x, z, top);
        if (ground != top && (own || ground < top)) relayer(x, z, top, ground, layers, own ? 0 : 1);
        if (own) return;
        if (end != null) set(x, top, z, BlockForms.inPlaceOf(end, world.at(x, top, z)));
        else writes.add(new Write(BlockPos3i.of(x, top, z), null, true));
    }

    /** Brings a column beside the slope to its bank; false when the ground already lies between the two banks. */
    private boolean onBank(int x, int z) {
        double off = plane.beyond(x, z) / options.sides;
        if (off > REACH) return false;
        double height = plane.top(x, z);
        int high = SmoothTop.full(height + off).y, low = SmoothTop.full(height - off).y;
        int ground = ground(x, high, z);
        if (ground > high) {
            if (!options.cut) return false;
            Block[] layers = layers(x, ground, z, startLayers);
            clear(x, z, high, ground);
            relayer(x, z, high, ground, layers, 0);
            return true;
        }
        if (ground >= low || ground < lowestY || low - ground > REACH || !options.fill) return false;
        Block[] layers = layers(x, ground, z, startLayers);
        clearPlants(x, z, low);
        relayer(x, z, low, ground, layers, 0);
        return true;
    }

    /**
     * The y of the ground a column has for a surface at {@code top}: the top of what stands in the way above it, else the
     * ground below; under {@link #lowestY} when there is none.
     */
    private int ground(int x, int top, int z) {
        int last = top;
        for (int y = top + 1; y <= highestY && y <= top + REACH && y - last <= HEADROOM; y++) {
            if (GroundColumn.isGround(world.at(x, y, z))) last = y;
        }
        if (last > top) return last;
        int lowest = Math.max(lowestY, top - REACH);
        int found = GroundColumn.below(world, x, Math.min(top, highestY), z, lowest);
        return found == GroundColumn.NONE ? lowestY - 1 : found;
    }

    /** Air from over {@code top} up to {@code ground}, and the plants and trunk that stood on it. */
    private void clear(int x, int z, int top, int ground) {
        for (int y = top + 1; y <= ground; y++) if (!TerrainFaces.isAir(world.at(x, y, z))) set(x, y, z, null);
        clearPlants(x, z, ground);
    }

    /** The plants and the trunk right over {@code y}: nothing would hold them, or they would stand in the slope. */
    private void clearPlants(int x, int z, int y) {
        for (int up = y + 1; up <= highestY && up <= y + REACH; up++) {
            Block b = world.at(x, up, z);
            if (!TerrainFaces.solid(b) || GroundColumn.isGround(b)) return;
            set(x, up, z, null);
        }
    }

    /**
     * Puts a column's own layers under its new top, {@code first} layers down from the top on (1 leaves the top itself to
     * the given surface). Without ground below only the top is laid.
     */
    private void relayer(int x, int z, int top, int ground, Block[] layers, int first) {
        if (ground < lowestY) {
            if (first == 0) set(x, top, z, layers[0]);
            return;
        }
        int down = ground < top ? Math.max(top - ground, 0) + LAYERS : LAYERS;
        for (int k = first; k < down; k++) {
            int y = top - k;
            if (y < lowestY) return;
            Block now = world.at(x, y, z);
            if (y <= ground && k > 0 && (now == null || now.getDataKey() != null || !GroundColumn.isGround(now))) return;
            if (y <= ground && k > 0 && !SurfaceSmoothing.spreadable(now)) continue;   // an ore stays
            Block want = layers[Math.min(k, LAYERS - 1)];
            if (!TerrainFaces.same(now, want)) set(x, y, z, want);
        }
    }

    /** A column's top blocks from {@code ground} down, or {@code none} when it has no plain full block to take. */
    private Block[] layers(int x, int ground, int z, Block[] none) {
        Block[] out = new Block[LAYERS];
        Block last = null;
        for (int k = 0; k < LAYERS; k++) {
            Block b = world.at(x, ground - k, z);
            boolean plain = GroundColumn.isGround(b) && SurfaceSmoothing.spreadable(b) && isFull(b);
            if (plain) {
                if (last == null) for (int i = 0; i < k; i++) out[i] = b;
                last = b;
            }
            out[k] = last;
        }
        return last == null ? none : out;
    }

    private static boolean isFull(Block b) {
        return PlatformBlockInfo.get().isFullCube(b.getId());
    }

    private static Block[] filled(Block b) {
        Block[] out = new Block[LAYERS];
        Arrays.fill(out, b);
        return out;
    }

    private void set(int x, int y, int z, Block block) {
        if (y < lowestY || y > highestY) return;
        writes.add(new Write(BlockPos3i.of(x, y, z), block, false));
    }
}
