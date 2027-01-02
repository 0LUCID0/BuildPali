package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Locale;

/**
 * FastAsyncWorldEdit's terrain masks, all read from the height of the ground around a block:
 * <ul>
 *   <li>{@code #angle[min][max]} (also {@code /[min][max]}): the slope — the steepest rise over the
 *       neighbouring columns, along x, z and both diagonals;</li>
 *   <li>{@code bend(min..max)}, its {@code #roc[min][max]}: the rate of change of the slope (how sharply
 *       it bends; negative on a ridge, positive in a gully);</li>
 *   <li>{@code peaks(min..max)} and {@code pits(min..max)}: the size of that bend, only where the ground
 *       falls (rises) to both sides. Its {@code #extrema} takes both by sign ({@link WorldEditMasks}).</li>
 * </ul>
 * Bounds are rise over run, or degrees with a {@code d} ({@code #angle[0d][30d]}); {@code -o} keeps
 * only exposed blocks. Only solid blocks pass. As in FAWE, a column's ground height is found once,
 * near the first block tested in it, and kept until the mask is bound again.
 */
public class SlopeMask implements WorldAwareMask {

    public enum Kind { ANGLE, BEND, PEAKS, PITS }

    private static final double ADJACENT = 0.5;
    private static final double DIAGONAL = 1 / Math.sqrt(8);
    /** How far up or down a column is searched for its ground. */
    private static final int SEARCH = 64;
    private static final int[][] AXES = {{1, 0}, {0, 1}, {1, 1}, {-1, 1}};

    private final Kind kind;
    private final double min;
    private final double max;
    private final boolean overlay;
    /** How many blocks to each side the ground is compared, 1 for the neighbouring columns. */
    private final int reach;
    private final Map<Long, Integer> heights = new ConcurrentHashMap<>();
    private WorldAccessor world;

    public SlopeMask(Kind kind, double min, double max, boolean overlay) {
        this(kind, min, max, overlay, 1);
    }

    /** {@code reach}: the slope over that many blocks to each side, so that small bumps count less. */
    public SlopeMask(Kind kind, double min, double max, boolean overlay, int reach) {
        this.kind = kind;
        this.min = min;
        this.max = max;
        this.overlay = overlay;
        this.reach = reach;
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        this.world = accessor;
        heights.clear();
    }

    @Override
    public boolean isWorldBound() {
        return world != null;
    }

    private boolean solidAt(int x, int y, int z) {
        String id = world.getBlockAt(BlockPos3i.of(x, y, z));
        return id != null && PlatformBlockInfo.get().isSolid(PlatformBlockInfo.namespaced(id));
    }

    /** The top of the ground in column (x, z) nearest {@code y}: up while solid, else down to the first solid. */
    private int height(int x, int y, int z) {
        long key = ((long) x << 32) ^ (z & 0xffffffffL);
        Integer known = heights.get(key);
        if (known != null) return known;
        int h;
        if (solidAt(x, y, z)) {
            h = y;
            for (int i = 0; i < SEARCH && solidAt(x, h + 1, z); i++) h++;
        } else {
            h = y - SEARCH;
            for (int i = 1; i <= SEARCH; i++) {
                if (solidAt(x, y - i, z)) {
                    h = y - i;
                    break;
                }
            }
        }
        heights.put(key, h);
        return h;
    }

    private boolean exposed(int x, int y, int z) {
        return !solidAt(x, y + 1, z) || !solidAt(x, y - 1, z) || !solidAt(x + 1, y, z) || !solidAt(x - 1, y, z)
            || !solidAt(x, y, z + 1) || !solidAt(x, y, z - 1);
    }

    @Override
    public int readDistance() {
        return SEARCH + reach;   // the columns to each side, searched up or down
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        if (world == null) return true;
        if (currentBlockId == null || !PlatformBlockInfo.get().isSolid(PlatformBlockInfo.namespaced(currentBlockId))) return false;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        if (overlay && !exposed(x, y, z)) return false;
        double v = value(x, y, z);
        if (kind == Kind.PEAKS) return v < 0 && -v >= min && -v <= max;
        if (kind == Kind.PITS) return v > 0 && v >= min && v <= max;
        return v >= min && v <= max;
    }

    /** The slope, or the signed change of slope with the largest size (FAWE's #anglecolor shades by it). */
    public double value(int x, int y, int z) {
        int base = kind == Kind.ANGLE ? 0 : height(x, y, z);
        double best = 0;
        for (int[] a : AXES) {
            double mod = (a[0] != 0 && a[1] != 0 ? DIAGONAL : ADJACENT) / reach;
            int up = height(x + a[0] * reach, y, z + a[1] * reach);
            int down = height(x - a[0] * reach, y, z - a[1] * reach);
            double v;
            if (kind == Kind.ANGLE) {
                v = Math.abs(up - down) * mod;
                if (v > best) best = v;
                continue;
            }
            int da = up - base, db = down - base;
            if (kind != Kind.BEND && (Integer.signum(da) != Integer.signum(db) || da == 0)) continue;
            v = (da + db) * mod;
            if (Math.abs(v) > Math.abs(best)) best = v;
        }
        return best;
    }

    @Override
    public String toString() {
        return kind.name().toLowerCase(Locale.ROOT) + "(" + bound(min) + ".." + (max == Double.POSITIVE_INFINITY ? "" : bound(max)) + (overlay ? ",exposed" : "") + ")";
    }

    /** The bound as it is written: angle() takes degrees, the others the slope itself. */
    private String bound(double slope) {
        return MaskFunctions.formatNum(kind == Kind.ANGLE ? Math.toDegrees(Math.atan(slope)) : slope);
    }
}
