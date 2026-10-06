package dev.buildpali.core.logic.brush;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * FastAsyncWorldEdit's transforms (/transform for a brush, //gtransform for every edit): where a
 * block an edit writes really goes. A chain of steps, ";" between them:
 * <ul>
 *   <li>{@code offset x y z} — moved by x, y, z;</li>
 *   <li>{@code spread d} (or {@code spread dx dy dz}) — moved by a random amount up to d each way;</li>
 *   <li>{@code scale s} (or {@code scale sx sy sz}) — stretched from the pivot (the brush's target):
 *       2 makes each block a 2×2×2 of itself, 0.5 keeps every other one;</li>
 *   <li>{@code rotate deg} — turned about the pivot's vertical axis, clockwise seen from above.</li>
 * </ul>
 */
public final class BrushTransform {

    private interface Step {
        void apply(BlockPos3i pivot, BlockPos3i pos, Random random, List<BlockPos3i> out);
    }

    private final List<Step> steps;
    private final String spec;

    private BrushTransform(List<Step> steps, String spec) {
        this.steps = steps;
        this.spec = spec;
    }

    public String spec() {
        return spec;
    }

    /** @throws IllegalArgumentException for a step it doesn't know, or bad numbers */
    public static BrushTransform parse(String spec) {
        if (spec == null || spec.trim().isEmpty()) throw new InputException("msg.parse.transform.empty_transform", "empty transform");
        List<Step> steps = new ArrayList<Step>();
        for (String part : spec.split(";")) {
            String[] w = part.trim().toLowerCase(Locale.ROOT).replace("#", "").split("[\\s\\[\\],]+");
            if (w.length == 0 || w[0].isEmpty()) continue;
            steps.add(step(w));
        }
        if (steps.isEmpty()) throw new InputException("msg.parse.transform.empty_transform", "empty transform");
        return new BrushTransform(steps, spec.trim());
    }

    private static Step step(String[] w) {
        String name = w[0];
        if (name.equals("offset")) {
            final int x = num(w, 1), y = num(w, 2), z = num(w, 3);
            return new Step() {
                @Override
                public void apply(BlockPos3i pivot, BlockPos3i p, Random r, List<BlockPos3i> out) {
                    out.add(p.add(x, y, z));
                }
            };
        }
        if (name.equals("spread")) {
            final int dx = num(w, 1), dy = w.length > 2 ? num(w, 2) : dx, dz = w.length > 3 ? num(w, 3) : dx;
            return new Step() {
                @Override
                public void apply(BlockPos3i pivot, BlockPos3i p, Random r, List<BlockPos3i> out) {
                    out.add(p.add(rand(r, dx), rand(r, dy), rand(r, dz)));
                }
            };
        }
        if (name.equals("scale")) {
            final double sx = dbl(w, 1), sy = w.length > 2 ? dbl(w, 2) : sx, sz = w.length > 3 ? dbl(w, 3) : sx;
            if (sx <= 0 || sy <= 0 || sz <= 0 || sx > 8 || sy > 8 || sz > 8) throw new InputException("msg.parse.transform.scale_above_at_most", "scale is above 0 and at most 8");
            return new Step() {
                @Override
                public void apply(BlockPos3i pivot, BlockPos3i p, Random r, List<BlockPos3i> out) {
                    int[] xs = span(p.getX() - pivot.getX(), sx);
                    int[] ys = span(p.getY() - pivot.getY(), sy);
                    int[] zs = span(p.getZ() - pivot.getZ(), sz);
                    if (xs == null || ys == null || zs == null) return;
                    for (int x = xs[0]; x <= xs[1]; x++)
                        for (int y = ys[0]; y <= ys[1]; y++)
                            for (int z = zs[0]; z <= zs[1]; z++)
                                out.add(pivot.add(x, y, z));
                }
            };
        }
        if (name.equals("rotate")) {
            double deg = dbl(w, 1);
            final double cos = Math.cos(Math.toRadians(deg)), sin = Math.sin(Math.toRadians(deg));
            return new Step() {
                @Override
                public void apply(BlockPos3i pivot, BlockPos3i p, Random r, List<BlockPos3i> out) {
                    int rx = p.getX() - pivot.getX(), rz = p.getZ() - pivot.getZ();
                    out.add(BlockPos3i.of(pivot.getX() + (int) Math.round(rx * cos - rz * sin), p.getY(),
                        pivot.getZ() + (int) Math.round(rx * sin + rz * cos)));
                }
            };
        }
        throw new InputException("msg.parse.transform.unknown_transform_step_offset_spread_sca", "unknown transform step: " + name + " (offset, spread, scale, rotate)", "name", name);
    }

    /**
     * The cells [lo, hi] that cell {@code r} (from the pivot) covers stretched by {@code s} on one
     * axis; shrunk, only the first of the cells landing on the same one keeps it (null for the rest).
     */
    static int[] span(int r, double s) {
        int lo = (int) Math.floor(r * s);
        if (s >= 1) return new int[]{lo, (int) Math.floor((r + 1) * s) - 1};
        return lo == (int) Math.floor((r - 1) * s) ? null : new int[]{lo, lo};
    }

    private static int rand(Random r, int d) {
        return d <= 0 ? 0 : r.nextInt(2 * d + 1) - d;
    }

    private static int num(String[] w, int i) {
        try {
            return w.length > i ? Integer.parseInt(w[i]) : 0;
        } catch (NumberFormatException e) {
            throw new InputException("msg.parse.transform.not_whole_number", "not a whole number: " + w[i], "value", w[i]);
        }
    }

    private static double dbl(String[] w, int i) {
        if (w.length <= i) throw new IllegalArgumentException(w[0] + " needs a number");
        try {
            return Double.parseDouble(w[i]);
        } catch (NumberFormatException e) {
            throw new InputException("msg.parse.transform.not_number", "not a number: " + w[i], "value", w[i]);
        }
    }

    /** Where a block written at {@code pos} goes (none, one or several places). */
    public List<BlockPos3i> apply(BlockPos3i pivot, BlockPos3i pos, Random random) {
        List<BlockPos3i> now = Collections.singletonList(pos);
        for (Step s : steps) {
            List<BlockPos3i> next = new ArrayList<BlockPos3i>();
            for (BlockPos3i p : now) s.apply(pivot, p, random, next);
            now = next;
        }
        return now;
    }
}
