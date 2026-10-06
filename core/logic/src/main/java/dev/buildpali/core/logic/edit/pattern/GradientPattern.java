package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlayerEditState;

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
 *       two distances from the box's centre) instead of the box's ends — what a brush needs.</li>
 * </ul>
 * The box is the player's selection, bound before each edit ({@link PlayerEditState}); with
 * neither a box nor a range the pattern keeps every block as it is.
 */
public class GradientPattern implements Pattern {

    public enum Axis { X, Y, Z, RADIAL }

    private final Axis axis;
    private final boolean reversed;
    private final Pattern[] stops;
    private final boolean dither;
    private final Double from;
    private final Double to;

    public GradientPattern(Axis axis, boolean reversed, Pattern[] stops, boolean dither, Double from, Double to) {
        if (stops == null || stops.length == 0) throw new InputException("msg.parse.pattern.gradient_needs_list", "A gradient needs a list");
        if ((from == null) != (to == null)) throw new InputException("msg.parse.pattern.gradient_range_needs_both_ends", "A gradient range needs both ends");
        this.axis = axis;
        this.reversed = reversed;
        this.stops = stops.clone();
        this.dither = dither;
        this.from = from;
        this.to = to;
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
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        double t = position(ctx, pos);
        if (Double.isNaN(t)) return null;
        return stops[band(t, pos)].apply(ctx, pos, currentBlock);
    }

    /** Where {@code pos} lies from 0 (first entry) to 1 (last), or NaN with nothing to measure by. */
    double position(PatternContext ctx, BlockPos3i pos) {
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
        double t = hi == lo ? 0 : (v - lo) / (hi - lo);
        t = Math.max(0, Math.min(1, t));
        return reversed ? 1 - t : t;
    }

    /** The entry for position {@code t}: equal bands, blended at their edges when dithered. */
    int band(double t, BlockPos3i pos) {
        int n = stops.length;
        double at = t * n;
        if (dither) at += noise(pos) - 0.5;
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
        return "#gradient[" + (reversed ? "-" : "") + axis.name().toLowerCase(java.util.Locale.ROOT) + "]["
            + stops.length + "]" + (dither ? "[dither]" : "") + (from != null ? "[" + from + "][" + to + "]" : "");
    }
}
