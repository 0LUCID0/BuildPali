package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlayerEditState;
import java.util.Locale;

/**
 * A gradient of blocks, like Axiom's Gradient Painter: {@code #gradient[axis][list]}. The list's
 * entries (blocks or patterns) take equal bands from one end to the other:
 * <ul>
 *   <li>axis {@code x}, {@code y} or {@code z} runs across the player's selection box, low to high
 *       ({@code -y}: high to low); {@code radial} (or {@code r}) runs from the box's centre out to
 *       its corners;</li>
 *   <li>{@code #gradient[y][list][dither]} blends each band into the next with a fixed per-block
 *       noise instead of a hard edge (the same block always gets the same answer, so an undo and
 *       redo match);</li>
 *   <li>{@code #gradient[y][list][from][to]} runs between two coordinates on the axis (for radial,
 *       two distances from the box's centre) instead of the box's ends — what a brush needs;</li>
 *   <li>{@code #gradient[line:x,y,z:x,y,z][list]} runs from the first point to the second, the same across every
 *       plane square to that direction; {@code #gradient[sphere:x,y,z:x,y,z][list]} runs out from the first point,
 *       the second point's distance being the last entry's (the gradient tool sends these);</li>
 *   <li>{@code smooth} eases the run in and out (the end entries get wider bands), {@code in} eases it at the start
 *       only (the first entries wider), {@code out} at the end only; {@code cut} leaves the blocks
 *       past either end as they are instead of giving them the end entries. Both go after the list, with
 *       {@code dither}, in any order.</li>
 * </ul>
 * The box is the player's selection, bound before each edit ({@link PlayerEditState}); with
 * neither a box nor a range the pattern keeps every block as it is.
 */
public class GradientPattern implements Pattern {

    public enum Axis { X, Y, Z, RADIAL, LINE, SPHERE }

    /** How the run's place maps to the entries: even, eased at both ends, at the start, or at the end. */
    public enum Curve {
        LINEAR, SMOOTH, IN, OUT;

        /** t (0..1) along the run to the place among the entries (0..1). */
        public double apply(double t) {
            switch (this) {
                case SMOOTH: return t * t * (3 - 2 * t);
                case IN: return t * t;
                case OUT: return 1 - (1 - t) * (1 - t);
                default: return t;
            }
        }

        /** The inverse: where along the run the entries reach {@code u}. */
        public double inverse(double u) {
            switch (this) {
                case IN: return Math.sqrt(u);
                case OUT: return 1 - Math.sqrt(1 - u);
                case SMOOTH: {
                    double lo = 0, hi = 1;
                    for (int k = 0; k < 40; k++) {
                        double mid = (lo + hi) / 2;
                        if (apply(mid) < u) lo = mid;
                        else hi = mid;
                    }
                    return (lo + hi) / 2;
                }
                default: return u;
            }
        }
    }

    private final Axis axis;
    private final boolean reversed;
    private final Pattern[] stops;
    private final double ditherStrength;
    private final Double from;
    private final Double to;
    private final double[] p1;
    private final double[] p2;
    private final Curve curve;
    private final boolean cut;

    public GradientPattern(Axis axis, boolean reversed, Pattern[] stops, boolean dither, Double from, Double to) {
        this(axis, reversed, stops, dither ? 1.0 : 0.0, from, to, null, null, Curve.LINEAR, false);
    }

    /**
     * {@code p1}, {@code p2}: the two points of a LINE or SPHERE (x, y, z each); {@code smooth}: ease in and out;
     * {@code cut}: leave blocks past the ends as they are.
     */
    public GradientPattern(Axis axis, boolean reversed, Pattern[] stops, boolean dither, Double from, Double to,
                           double[] p1, double[] p2, boolean smooth, boolean cut) {
        this(axis, reversed, stops, dither ? 1.0 : 0.0, from, to, p1, p2, smooth ? Curve.SMOOTH : Curve.LINEAR, cut);
    }

    /** As above, with any {@link Curve}. */
    public GradientPattern(Axis axis, boolean reversed, Pattern[] stops, boolean dither, Double from, Double to,
                           double[] p1, double[] p2, Curve curve, boolean cut) {
        this(axis, reversed, stops, dither ? 1.0 : 0.0, from, to, p1, p2, curve, cut);
    }

    /** Full constructor accepting a numeric {@code ditherStrength} ({@code 0} = none, {@code 1} = full band width). */
    public GradientPattern(Axis axis, boolean reversed, Pattern[] stops, double ditherStrength, Double from, Double to,
                           double[] p1, double[] p2, Curve curve, boolean cut) {
        if (stops == null || stops.length == 0) throw new InputException("msg.parse.pattern.gradient_needs_list", "A gradient needs a list");
        if ((from == null) != (to == null)) throw new InputException("msg.parse.pattern.gradient_range_needs_both_ends", "A gradient range needs both ends");
        if (ditherStrength < 0 || Double.isNaN(ditherStrength) || Double.isInfinite(ditherStrength)) {
            throw new InputException("msg.parse.pattern.invalid_dither", "Invalid dither strength: " + ditherStrength, "value", Double.toString(ditherStrength));
        }
        this.axis = axis;
        this.reversed = reversed;
        this.stops = stops.clone();
        this.ditherStrength = ditherStrength;
        this.from = from;
        this.to = to;
        if ((axis == Axis.LINE || axis == Axis.SPHERE) && (p1 == null || p2 == null || p1.length != 3 || p2.length != 3)) {
            throw new InputException("msg.parse.pattern.gradient_needs_two_points", "A line or sphere gradient needs two points");
        }
        this.p1 = p1 == null ? null : p1.clone();
        this.p2 = p2 == null ? null : p2.clone();
        this.curve = curve == null ? Curve.LINEAR : curve;
        this.cut = cut;
    }

    @Override
    public String getId() {
        return "gradient";
    }

    @Override
    public boolean readsCurrentBlock() {
        for (Pattern p : stops) if (p.readsCurrentBlock()) return true;
        return false;
    }

    @Override
    public boolean needsAllCells() {
        for (Pattern p : stops) if (p.needsAllCells()) return true;
        return false;
    }

    @Override
    public int readDistance() {
        int d = 0;
        for (Pattern p : stops) d = ReadDistance.max(d, ReadDistance.of(p));
        return d;
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        double t = position(ctx, pos);
        if (Double.isNaN(t)) return null;
        return stops[band(t, pos)].apply(ctx, pos, currentBlock);
    }

    /**
     * Where {@code pos} lies from 0 (first entry) to 1 (last), or NaN with nothing to measure by, or past an end
     * when cut.
     */
    double position(PatternContext ctx, BlockPos3i pos) {
        double raw = rawPosition(ctx, pos);
        if (Double.isNaN(raw)) return Double.NaN;
        if (cut && (raw < -1e-9 || raw > 1 + 1e-9)) return Double.NaN;
        double t = Math.max(0, Math.min(1, raw));
        t = curve.apply(t);
        return reversed ? 1 - t : t;
    }

    /** Where {@code pos} lies along the gradient, 0 at the start and 1 at the end, not clamped; NaN when unknown. */
    private double rawPosition(PatternContext ctx, BlockPos3i pos) {
        if (axis == Axis.LINE || axis == Axis.SPHERE) {
            double dx = p2[0] - p1[0], dy = p2[1] - p1[1], dz = p2[2] - p1[2];
            double px = pos.getX() - p1[0], py = pos.getY() - p1[1], pz = pos.getZ() - p1[2];
            double len2 = dx * dx + dy * dy + dz * dz;
            if (len2 < 1e-12) return 0;
            if (axis == Axis.LINE) return (px * dx + py * dy + pz * dz) / len2;
            return Math.sqrt((px * px + py * py + pz * pz) / len2);
        }
        // bound when the edit starts, so moving the selection during a long edit changes nothing
        BlockPos3i[] box = ctx != null && ctx.getPlayer() != null
            ? PlayerEditState.selection(ctx.getPlayer().getUniqueId().toString()) : null;
        double lo, hi, v;
        if (axis == Axis.RADIAL) {
            if (box == null) return Double.NaN;
            double cx = (box[0].getX() + box[1].getX()) / 2.0;
            double cy = (box[0].getY() + box[1].getY()) / 2.0;
            double cz = (box[0].getZ() + box[1].getZ()) / 2.0;
            double dx = pos.getX() - cx, dy = pos.getY() - cy, dz = pos.getZ() - cz;
            v = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (from != null) {
                lo = from;
                hi = to;
            } else {
                double ex = (box[1].getX() - box[0].getX()) / 2.0;
                double ey = (box[1].getY() - box[0].getY()) / 2.0;
                double ez = (box[1].getZ() - box[0].getZ()) / 2.0;
                lo = 0;
                hi = Math.sqrt(ex * ex + ey * ey + ez * ez);
            }
        } else {
            v = axis == Axis.X ? pos.getX() : axis == Axis.Y ? pos.getY() : pos.getZ();
            if (from != null) {
                lo = from;
                hi = to;
            } else if (box != null) {
                lo = axis == Axis.X ? box[0].getX() : axis == Axis.Y ? box[0].getY() : box[0].getZ();
                hi = axis == Axis.X ? box[1].getX() : axis == Axis.Y ? box[1].getY() : box[1].getZ();
            } else {
                return Double.NaN;
            }
        }
        return hi == lo ? 0 : (v - lo) / (hi - lo);
    }

    /** The entry for position {@code t}: equal bands, blended at their edges when dithered. */
    int band(double t, BlockPos3i pos) {
        int n = stops.length;
        double at = t * n;
        if (ditherStrength > 0) at += (noise(pos) - 0.5) * ditherStrength;
        return Math.max(0, Math.min(n - 1, (int) Math.floor(at)));
    }

    /** A fixed value in [0, 1) for each block. */
    static double noise(BlockPos3i pos) {
        long h = pos.getX() * 0x9E3779B97F4A7C15L ^ pos.getY() * 0xC2B2AE3D27D4EB4FL ^ pos.getZ() * 0x165667B19E3779F9L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("gradient(");
        String ax = axis.name().toLowerCase(Locale.ROOT);
        if (reversed) sb.append('-');
        if (p1 != null) {
            sb.append(ax).append('(').append(point(p1)).append(',').append(point(p2)).append(')');
        } else {
            sb.append(ax);
        }
        for (Pattern s : stops) {
            sb.append(',').append(s);
        }
        if (from != null) {
            sb.append(",from=").append(fmt(from)).append(",to=").append(fmt(to));
        }
        if (ditherStrength > 0) {
            sb.append(",dither=").append(ditherStrength == 1.0
                ? "true"
                : dev.buildpali.core.logic.edit.mask.MaskFunctions.formatNum(ditherStrength));
        }
        if (curve != Curve.LINEAR) {
            sb.append(",curve=").append(curve.name().toLowerCase(Locale.ROOT));
        }
        if (cut) {
            sb.append(",cut=true");
        }
        sb.append(')');
        return sb.toString();
    }

    private static String point(double[] p) {
        return fmt(p[0]) + "," + fmt(p[1]) + "," + fmt(p[2]);
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? Long.toString((long) v) : Double.toString(v);
    }
}
