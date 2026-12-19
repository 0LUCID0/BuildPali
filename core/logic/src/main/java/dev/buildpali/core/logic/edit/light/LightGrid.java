package dev.buildpali.core.logic.edit.light;

import java.util.ArrayDeque;
import java.util.BitSet;

/**
 * What light placement knows about a box of the world: each cell's light cost, blocked faces, openness and block light.
 *
 * <p>The platform fills it once from the world; the solver reads only these arrays, so it runs without a world and the
 * same input always gives the same answer. The read box is the work box grown by a margin, so light that leaves the work
 * box and comes back is still counted; targets and candidates lie only in the work box.</p>
 *
 * <p>Parts: cell arrays and setters; the inside/outside split (a flood from the read box's faces through open cells);
 * target and candidate sets for the options.</p>
 */
public final class LightGrid {

    /** No collision: a light target cell and the path of the inside/outside flood. */
    public static final int OPEN = 1;
    /** A monster could spawn here (the game's own check). */
    public static final int SPAWN = 2;
    /** The source block can be placed here: an air cell where the source can stand. */
    public static final int ON_OK = 4;
    /** A solid surface block the source may replace (a full opaque block that occludes by no shape). */
    public static final int FLUSH_OK = 8;

    /** Side of an open cell: not open, reachable from the read box's faces, or enclosed by the build. */
    public static final byte SIDE_NONE = 0, SIDE_OUT = 1, SIDE_IN = 2;

    /** Which open air the tool lights. */
    public enum Side { INSIDE, OUTSIDE, BOTH }

    /** Where the sources go: in air on the surface, or replacing surface blocks. */
    public enum Mount { ON, FLUSH }

    final int minX, minY, minZ, sx, sy, sz;
    final int wx0, wy0, wz0, wx1, wy1, wz1;
    final byte[] opacity;
    final byte[] blocked;
    final byte[] flags;
    final byte[] light;
    private byte[] side;

    /**
     * A read box of {@code sx*sy*sz} cells from {@code (minX,minY,minZ)}, with the work box
     * {@code [w0..w1]} (world coordinates, inclusive) inside it. Every cell starts opaque and closed.
     */
    public LightGrid(int minX, int minY, int minZ, int sx, int sy, int sz,
                     int wx0, int wy0, int wz0, int wx1, int wy1, int wz1) {
        if (sx <= 0 || sy <= 0 || sz <= 0) throw new IllegalArgumentException("empty grid");
        long n = (long) sx * sy * sz;
        if (n > Integer.MAX_VALUE / 2) throw new IllegalArgumentException("grid too large");
        this.minX = minX; this.minY = minY; this.minZ = minZ;
        this.sx = sx; this.sy = sy; this.sz = sz;
        this.wx0 = Math.max(wx0, minX); this.wy0 = Math.max(wy0, minY); this.wz0 = Math.max(wz0, minZ);
        this.wx1 = Math.min(wx1, minX + sx - 1); this.wy1 = Math.min(wy1, minY + sy - 1); this.wz1 = Math.min(wz1, minZ + sz - 1);
        int size = (int) n;
        opacity = new byte[size];
        blocked = new byte[size];
        flags = new byte[size];
        light = new byte[size];
        java.util.Arrays.fill(opacity, (byte) 15);
    }

    public int size() { return opacity.length; }

    /** Cell index of world {@code (x,y,z)}, or -1 outside the read box. */
    public int index(int x, int y, int z) {
        int lx = x - minX, ly = y - minY, lz = z - minZ;
        if (lx < 0 || ly < 0 || lz < 0 || lx >= sx || ly >= sy || lz >= sz) return -1;
        return (ly * sz + lz) * sx + lx;
    }

    public int x(int i) { return minX + i % sx; }
    public int y(int i) { return minY + i / (sx * sz); }
    public int z(int i) { return minZ + (i / sx) % sz; }

    /** Whether cell {@code i} lies in the work box. */
    public boolean inWork(int i) {
        int x = x(i), y = y(i), z = z(i);
        return x >= wx0 && x <= wx1 && y >= wy0 && y <= wy1 && z >= wz0 && z <= wz1;
    }

    /**
     * Sets one cell: {@code opacity} is the light it takes from light entering it (the game spends max(1, opacity)),
     * {@code flags} a mix of {@link #OPEN}, {@link #SPAWN}, {@link #ON_OK}, {@link #FLUSH_OK}, {@code blockLight} its
     * current block light.
     */
    public void set(int x, int y, int z, int opacity, int flags, int blockLight) {
        int i = index(x, y, z);
        if (i < 0) return;
        this.opacity[i] = (byte) Math.max(0, Math.min(15, opacity));
        this.flags[i] = (byte) flags;
        this.light[i] = (byte) Math.max(0, Math.min(15, blockLight));
        side = null;
    }

    /** Marks that light cannot cross between {@code (x,y,z)} and its neighbour on +X (axis 0), +Y (1) or +Z (2). */
    public void blockFace(int x, int y, int z, int axis) {
        int i = index(x, y, z);
        if (i >= 0) blocked[i] |= (byte) (1 << axis);
    }

    public int flags(int i) { return flags[i]; }

    public int light(int i) { return light[i]; }

    public boolean open(int i) { return (flags[i] & OPEN) != 0; }

    /** Side of every cell ({@link #SIDE_NONE}, {@link #SIDE_OUT}, {@link #SIDE_IN}); computed once per fill. */
    public byte[] sides() {
        if (side != null) return side;
        byte[] s = new byte[size()];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < s.length; i++) {
            if (!open(i)) continue;
            int lx = i % sx, ly = i / (sx * sz), lz = (i / sx) % sz;
            if (lx == 0 || ly == 0 || lz == 0 || lx == sx - 1 || ly == sy - 1 || lz == sz - 1) {
                s[i] = SIDE_OUT;
                queue.add(i);
            }
        }
        int[] nb = new int[6];
        while (!queue.isEmpty()) {
            int i = queue.poll();
            int k = neighbours(i, nb);
            for (int j = 0; j < k; j++) {
                int n = nb[j];
                if (s[n] == SIDE_NONE && open(n)) {
                    s[n] = SIDE_OUT;
                    queue.add(n);
                }
            }
        }
        for (int i = 0; i < s.length; i++) if (s[i] == SIDE_NONE && open(i)) s[i] = SIDE_IN;
        side = s;
        return s;
    }

    /** Whether side {@code s} of an open cell matches {@code want}. */
    static boolean matches(byte s, Side want) {
        if (s == SIDE_NONE) return false;
        return want == Side.BOTH || (want == Side.OUTSIDE ? s == SIDE_OUT : s == SIDE_IN);
    }

    /**
     * Cells in the work box on {@code side} that must reach {@code target}: open (and spawnable when {@code spawnOnly})
     * and below the target now. Cells already lit by existing light are left out.
     */
    public BitSet targets(Side want, boolean spawnOnly, int target) {
        byte[] s = sides();
        BitSet out = new BitSet(size());
        for (int i = 0; i < s.length; i++) {
            if (!matches(s[i], want) || !inWork(i)) continue;
            if (spawnOnly && (flags[i] & SPAWN) == 0) continue;
            if (light[i] < target) out.set(i);
        }
        return out;
    }

    /**
     * Cells in the work box a source may take: for {@link Mount#ON} air cells on {@code side} where it can stand, for
     * {@link Mount#FLUSH} replaceable surface blocks touching an open cell on {@code side}.
     */
    public BitSet candidates(Side want, Mount mount) {
        byte[] s = sides();
        BitSet out = new BitSet(size());
        int[] nb = new int[6];
        for (int i = 0; i < s.length; i++) {
            if (!inWork(i)) continue;
            if (mount == Mount.ON) {
                if ((flags[i] & ON_OK) != 0 && matches(s[i], want)) out.set(i);
            } else if ((flags[i] & FLUSH_OK) != 0) {
                int k = neighbours(i, nb);
                for (int j = 0; j < k; j++) {
                    if (matches(s[nb[j]], want)) {
                        out.set(i);
                        break;
                    }
                }
            }
        }
        return out;
    }

    /** Fills {@code out} with the in-box 6-neighbours of {@code i}; returns how many. */
    int neighbours(int i, int[] out) {
        int lx = i % sx, ly = i / (sx * sz), lz = (i / sx) % sz, layer = sx * sz, k = 0;
        if (lx > 0) out[k++] = i - 1;
        if (lx < sx - 1) out[k++] = i + 1;
        if (ly > 0) out[k++] = i - layer;
        if (ly < sy - 1) out[k++] = i + layer;
        if (lz > 0) out[k++] = i - sx;
        if (lz < sz - 1) out[k++] = i + sx;
        return k;
    }
}
