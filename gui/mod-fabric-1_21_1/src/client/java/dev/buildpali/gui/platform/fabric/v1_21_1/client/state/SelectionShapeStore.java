package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The blocks of the current selection when it is not a plain box (magic select, a union of
 * boxes, a sphere...), from the server's selection_shape payload, so the viewport can show
 * exactly what is selected rather than its bounding box. Empty for a plain box.
 */
public final class SelectionShapeStore {

    /** A face of a selected block that borders an unselected one: what the overlay draws. */
    public record Face(int x, int y, int z, Direction dir) {}

    private static volatile Set<Long> blocks = Collections.emptySet();
    private static volatile List<Face> faces = Collections.emptyList();

    private SelectionShapeStore() {}

    private static long[] incoming = new long[0];

    /**
     * From the network receiver: part {@code part} of {@code parts} of a set of blocks (a lasso or magic select past
     * 16384 blocks comes in parts); the last part sets them.
     */
    public static synchronized void setPart(long[] packed, int part, int parts) {
        long[] p = packed == null ? new long[0] : packed;
        if (part == 0) incoming = new long[0];
        long[] joined = java.util.Arrays.copyOf(incoming, incoming.length + p.length);
        System.arraycopy(p, 0, joined, incoming.length, p.length);
        incoming = joined;
        if (part >= parts - 1) {
            long[] all = incoming;
            incoming = new long[0];
            set(all);
        }
    }

    /** All the blocks at once; the exposed faces are worked out once here, not per frame. */
    public static void set(long[] packed) {
        if (packed == null || packed.length == 0) {
            clear();
            return;
        }
        Set<Long> set = new HashSet<>(packed.length * 2);
        for (long p : packed) set.add(p);
        blocks = Collections.unmodifiableSet(set);
        faces = Collections.unmodifiableList(facesOf(set));
    }

    /** The faces of {@code set}'s blocks that border a block not in it (what the overlay draws). */
    public static List<Face> facesOf(Set<Long> set) {
        List<Face> out = new ArrayList<>();
        BlockPos.Mutable n = new BlockPos.Mutable();
        for (long p : set) {
            int x = BlockPos.unpackLongX(p), y = BlockPos.unpackLongY(p), z = BlockPos.unpackLongZ(p);
            for (Direction d : Direction.values()) {
                n.set(x + d.getOffsetX(), y + d.getOffsetY(), z + d.getOffsetZ());
                if (!set.contains(n.asLong())) out.add(new Face(x, y, z, d));
            }
        }
        return out;
    }

    /** The selected blocks (packed), for a preview combining them with what a tool is about to select. */
    public static Set<Long> blocks() {
        return blocks;
    }

    public static void clear() {
        blocks = Collections.emptySet();
        faces = Collections.emptyList();
        RegistryIdStore.set(ANALYTIC_KIND, List.of());
    }

    private static final String ANALYTIC_KIND = "sel_shape";

    private static List<String> shapeLine;
    private static dev.buildpali.api.region.Region shapeRegion;

    /**
     * The selection's shape as the server wrote it ("sel_shape": a sphere, cylinder, ellipsoid, box, their unions,
     * intersections, differences, a shape fitted into a new box - RegionCodec), or null for a plain box or a set of
     * single blocks (those come as {@link #blocks()}). Drawn at any size, where the blocks stop at 16384.
     */
    public static dev.buildpali.api.region.Region shape() {
        List<String> got = RegistryIdStore.get(ANALYTIC_KIND);
        if (got != shapeLine) {   // the same list while unchanged: decode once
            shapeLine = got;
            shapeRegion = got.isEmpty() ? null : dev.buildpali.api.region.RegionCodec.decode(got.get(0));
        }
        return shapeRegion;
    }

    private static Set<Long> regionBlocks;
    private static dev.buildpali.api.region.Region blockRegion;

    /**
     * The selection's shape, whichever way it came: written as a line ({@link #shape()}), else its set of blocks as a
     * region; null for a plain box. What the selection is drawn from - one way for every tool's selection.
     */
    public static dev.buildpali.api.region.Region region() {
        dev.buildpali.api.region.Region s = shape();
        if (s != null) return s;
        Set<Long> b = blocks;
        if (b.isEmpty()) return null;
        if (b != regionBlocks) {
            regionBlocks = b;
            java.util.List<dev.buildpali.api.world.BlockPos3i> list = new java.util.ArrayList<>(b.size());
            for (long l : b) list.add(dev.buildpali.api.world.BlockPos3i.of(BlockPos.unpackLongX(l), BlockPos.unpackLongY(l), BlockPos.unpackLongZ(l)));
            blockRegion = new dev.buildpali.api.region.BlockSetRegion(list);
        }
        return blockRegion;
    }

    /** The selection as a region for combining in a preview: its shape, else its box; null with none. */
    public static dev.buildpali.api.region.Region selectionRegion() {
        dev.buildpali.api.region.Region r = region();
        if (r != null) return r;
        EditorState st = EditorState.get();
        if (st.selectionPos1 == null || st.selectionPos2 == null) return null;
        BlockPos a = st.selectionPos1, b = st.selectionPos2;
        return new dev.buildpali.api.region.CuboidRegion(dev.buildpali.api.world.BlockPos3i.of(a.getX(), a.getY(), a.getZ()),
            dev.buildpali.api.world.BlockPos3i.of(b.getX(), b.getY(), b.getZ()));
    }

    /**
     * What a tool's result ({@code made}) would make of the selection in {@code mode} (new, union, subtract, intersect), by
     * the rule the server uses (RegionSetOps): a preview that is the selection made.
     */
    public static dev.buildpali.api.region.Region combined(dev.buildpali.api.region.Region made, String mode) {
        if (made == null) return null;
        if (mode == null || "new".equals(mode)) return made;
        dev.buildpali.api.region.Region base = selectionRegion();
        if (base == null) return "union".equals(mode) ? made : null;
        dev.buildpali.api.region.Region r = dev.buildpali.api.region.RegionSetOps.merge(base, made, mode);
        return dev.buildpali.api.region.RegionSetOps.emptyBounds(r) ? null : r;
    }

    private static volatile dev.buildpali.api.region.Region dragBase;

    /** A box select pressed: the selection there was, for its preview to combine with (its corners move with the drag). */
    public static void captureBase() {
        dragBase = selectionRegion();
    }

    /** {@link #combined} against the selection kept by {@link #captureBase}. */
    public static dev.buildpali.api.region.Region combinedWithBase(dev.buildpali.api.region.Region made, String mode) {
        if (made == null) return null;
        if (mode == null || "new".equals(mode)) return made;
        dev.buildpali.api.region.Region base = dragBase;
        if (base == null) return "union".equals(mode) ? made : null;
        dev.buildpali.api.region.Region r = dev.buildpali.api.region.RegionSetOps.merge(base, made, mode);
        return dev.buildpali.api.region.RegionSetOps.emptyBounds(r) ? null : r;
    }

    /** A key for {@link #region()}: the same while the shape or the blocks are the same. */
    public static Object regionKey() {
        String k = shapeKey();
        return k != null ? k : (blocks.isEmpty() ? null : (Object) blocks);
    }

    /** The text the shape came as (a key for its drawing: the same text, the same shape). */
    public static String shapeKey() {
        List<String> got = RegistryIdStore.get(ANALYTIC_KIND);
        return got.isEmpty() ? null : got.get(0);
    }

    public static List<Face> faces() {
        return faces;
    }

    public static boolean contains(BlockPos pos) {
        return blocks.contains(pos.asLong());
    }

    public static int size() {
        return blocks.size();
    }

    /**
     * Whether {@code region} is a plain box (a box, a box fitted to a new box, boxes intersected): shown as a box (its
     * lines, its W x H x D), not as blocks.
     */
    public static boolean isBox(dev.buildpali.api.region.Region region) {
        if (region instanceof dev.buildpali.api.region.CuboidRegion) return true;
        if (region instanceof dev.buildpali.api.region.FittedRegion f) return isBox(f.shape());
        if (region instanceof dev.buildpali.api.region.CompositeRegions.IntersectionRegion in) {
            for (dev.buildpali.api.region.Region m : in.members()) if (!isBox(m)) return false;
            return true;
        }
        return false;
    }

    private static final java.util.concurrent.ExecutorService COUNTER = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "buildpali-selection-count");
        t.setDaemon(true);
        return t;
    });
    private static volatile Object countKey;
    private static volatile long count = -1;
    private static volatile Object countAsked;

    /**
     * How many blocks the selection's shape has when it is not a plain box (a sphere, a union, a lasso...): -1 for a
     * plain box or no shape, or while it is being counted (off this thread: a big sphere takes a moment).
     */
    public static long blockCount() {
        dev.buildpali.api.region.Region r = region();
        if (r == null || isBox(r)) return -1;
        if (r instanceof dev.buildpali.api.region.BlockSetRegion) return blocks.size();
        Object k = regionKey();
        if (java.util.Objects.equals(k, countKey)) return count;
        if (!java.util.Objects.equals(k, countAsked)) {
            countAsked = k;
            COUNTER.execute(() -> {
                long n = 0;
                try {
                    for (dev.buildpali.api.world.BlockPos3i ignored : r.positions()) n++;
                } catch (RuntimeException e) {
                    n = -1;
                }
                count = n;
                countKey = k;
            });
        }
        return -1;
    }
}
