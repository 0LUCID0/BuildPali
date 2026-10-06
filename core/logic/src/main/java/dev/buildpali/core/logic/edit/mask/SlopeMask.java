package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FastAsyncWorldEdit's terrain masks, all read from the height of the ground around a block:
 * <ul>
 *   <li>{@code #angle[min][max]} (also {@code /[min][max]}): the slope — the steepest rise over the
 *       neighbouring columns, along x, z and both diagonals;</li>
 *   <li>{@code #roc[min][max]}: the rate of change of the slope (how sharply it bends; negative on a
 *       ridge, positive in a gully);</li>
 *   <li>{@code #extrema[min][max]}: the same, only where both sides go the same way — peaks and pits.</li>
 * </ul>
 * Bounds are rise over run, or degrees with a {@code d} ({@code #angle[0d][30d]}); {@code -o} keeps
 * only exposed blocks. Only solid blocks pass. As in FAWE, a column's ground height is found once,
 * near the first block tested in it, and kept until the mask is bound again.
 */
public class SlopeMask implements WorldAwareMask {

    public enum Kind { ANGLE, ROC, EXTREMA }

    private static final double ADJACENT = 0.5;
    private static final double DIAGONAL = 1 / Math.sqrt(8);
    /** How far up or down a column is searched for its ground. */
    private static final int SEARCH = 64;
    private static final int[][] AXES = {{1, 0}, {0, 1}, {1, 1}, {-1, 1}};

    private final Kind kind;
    private final double min;
    private final double max;
    private final boolean overlay;
    private final Map<Long, Integer> heights = new ConcurrentHashMap<>();
    private WorldAccessor world;

    public SlopeMask(Kind kind, double min, double max, boolean overlay) {
        this.kind = kind;
        this.min = min;
        this.max = max;
        this.overlay = overlay;
    }

    /** "30d" → tan 30°, "0.5" → 0.5; both bounds in degrees or neither. */
    public static double[] bounds(String lo, String hi) {
        boolean degLo = lo.trim().toLowerCase(java.util.Locale.ROOT).endsWith("d");
        boolean degHi = hi.trim().toLowerCase(java.util.Locale.ROOT).endsWith("d");
        if (degLo != degHi) {
            throw new InputException("msg.parse.mask.give_both_angle_bounds_degrees_d_neither", "Give both angle bounds in degrees (30d) or neither: " + lo + ", " + hi, "lo", lo, "hi", hi);
        }
        double a = Double.parseDouble(degLo ? lo.trim().substring(0, lo.trim().length() - 1) : lo.trim());
        double b = Double.parseDouble(degHi ? hi.trim().substring(0, hi.trim().length() - 1) : hi.trim());
        if (degLo) {
            a = Math.tan(Math.toRadians(a));
            b = Math.tan(Math.toRadians(b));
        }
        return new double[]{a, b};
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
    public boolean test(BlockPos3i pos, String currentBlockId) {
        if (world == null) return true;
        if (currentBlockId == null || !PlatformBlockInfo.get().isSolid(PlatformBlockInfo.namespaced(currentBlockId))) return false;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        if (overlay && !exposed(x, y, z)) return false;
        double v = value(x, y, z);
        return kind == Kind.EXTREMA ? v > min && v < max : v >= min && v <= max;
    }

    /** The slope, or the signed change of slope with the largest size (FAWE's #anglecolor shades by it). */
    public double value(int x, int y, int z) {
        int base = kind == Kind.ANGLE ? 0 : height(x, y, z);
        double best = 0;
        for (int[] a : AXES) {
            double mod = a[0] != 0 && a[1] != 0 ? DIAGONAL : ADJACENT;
            int up = height(x + a[0], y, z + a[1]);
            int down = height(x - a[0], y, z - a[1]);
            double v;
            if (kind == Kind.ANGLE) {
                v = Math.abs(up - down) * mod;
                if (v > best) best = v;
                continue;
            }
            int da = up - base, db = down - base;
            if (kind == Kind.EXTREMA && (Integer.signum(da) != Integer.signum(db) || da == 0)) continue;
            v = (da + db) * mod;
            if (Math.abs(v) > Math.abs(best)) best = v;
        }
        return best;
    }

    @Override
    public String toString() {
        return "#" + kind.name().toLowerCase(java.util.Locale.ROOT) + "[" + min + "][" + max + "]" + (overlay ? "[-o]" : "");
    }
}
