package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.paint.Dither;
import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlayerEditState;
import java.util.Locale;

/**
 * {@code gradient(axis,pattern,...)}, like Axiom's Gradient Painter: the entries (blocks or patterns) take equal bands from
 * one end to the other.
 * <ul>
 *   <li>axis {@code x}, {@code y} or {@code z} runs across the player's selection box, low to high ({@code -y}: high to
 *       low); {@code radial} runs from the box's centre out to its corners;</li>
 *   <li>{@code from=} and {@code to=} run it between two coordinates on the axis (for radial, two distances from the
 *       centre) instead of the box's ends: what a brush needs;</li>
 *   <li>{@code line(...)} runs from the first point to the second, the same across every plane square to that direction;
 *       {@code sphere(...)} runs out from the first point, the second one's distance being the last entry's (the gradient
 *       tool sends these);</li>
 *   <li>{@code path} runs along the path being laid, from its first point to its last ({@code generate path line});</li>
 *   <li>{@code dither=} mixes each band into the next by a {@link Dither}, over {@code blend=} of a band;</li>
 *   <li>{@code curve=smooth} eases the run in and out (the end entries get wider bands), {@code in} at the start only,
 *       {@code out} at the end only; {@code cut=true} leaves the blocks past either end as they are.</li>
 * </ul>
 * The box is the player's selection, bound before each edit ({@link PlayerEditState}); with neither a box nor a range the
 * pattern keeps every block as it is.
 */
public class GradientPattern implements Pattern {

    public enum Axis { X, Y, Z, RADIAL, LINE, SPHERE, PATH }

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
    private final Dither dither;
    private final double blend;
    private final Double from;
    private final Double to;
    private final double[] p1;
    private final double[] p2;
    private final Curve curve;
    private final boolean cut;
    private final PatternParser.PathResolver path;

    /**
     * {@code blend}: how much of a band is mixed into its neighbour ({@code 1} = all of it); {@code p1}, {@code p2}: the
     * two points of a LINE or SPHERE (x, y, z each); {@code cut}: leave blocks past the ends as they are.
     */
    public GradientPattern(Axis axis, boolean reversed, Pattern[] stops, Dither dither, double blend, Double from, Double to,
                           double[] p1, double[] p2, Curve curve, boolean cut) {
        this(axis, reversed, stops, dither, blend, from, to, p1, p2, curve, cut, null);
    }

    /** {@code path}: what a PATH gradient runs along. */
    GradientPattern(Axis axis, boolean reversed, Pattern[] stops, Dither dither, double blend, Double from, Double to,
                    double[] p1, double[] p2, Curve curve, boolean cut, PatternParser.PathResolver path) {
        if (stops == null || stops.length == 0) throw new InputException("msg.parse.pattern.gradient_needs_list", "A gradient needs a list");
        if ((from == null) != (to == null)) throw new InputException("msg.parse.pattern.gradient_range_needs_both_ends", "A gradient range needs both ends");
        this.axis = axis;
        this.reversed = reversed;
        this.stops = stops.clone();
        this.dither = dither;
        this.blend = blend;
        this.from = from;
        this.to = to;
        if ((axis == Axis.LINE || axis == Axis.SPHERE) && (p1 == null || p2 == null || p1.length != 3 || p2.length != 3)) {
            throw new InputException("msg.parse.pattern.gradient_needs_two_points", "A line or sphere gradient needs two points");
        }
        this.p1 = p1 == null ? null : p1.clone();
        this.p2 = p2 == null ? null : p2.clone();
        this.curve = curve == null ? Curve.LINEAR : curve;
        this.cut = cut;
        this.path = path;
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
        if (axis == Axis.PATH) return path.along(pos);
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
        if (dither != Dither.NONE) at += (dither.at(pos.getX(), pos.getY(), pos.getZ()) - 0.5) * blend;
        return Math.max(0, Math.min(n - 1, (int) Math.floor(at)));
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
        if (dither != Dither.NONE) {
            sb.append(",dither=").append(dither.word());
            if (blend != 1.0) sb.append(",blend=").append(dev.buildpali.core.logic.edit.mask.MaskFunctions.formatNum(blend));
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
