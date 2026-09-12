package dev.buildpali.core.logic.brush;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * FastAsyncWorldEdit's catenary brush: a rope hanging between two clicks. The first click
 * holds one end; the second hangs a chain {@code slack} times as long as the straight
 * distance between them, and lets go of the first end — with {@code chain}, the second end
 * starts the next rope. {@code size} thickens the rope into a tube of that radius,
 * {@code hollow} leaves the tube empty. FAWE fits a spline through the curve's lowest point;
 * this follows the catenary itself.
 */
public class CatenaryBrush extends AbstractBrush implements BrushTool {

    private final Pattern pattern;
    private final double slack;
    private final boolean hollow;
    private final boolean chain;
    /** The end the first click holds; null until then. */
    private BlockPos3i start;

    public CatenaryBrush(Pattern pattern, double slack, int size, boolean hollow, boolean chain) {
        this.pattern = pattern;
        this.slack = Math.max(1.0, Math.min(10.0, slack));
        this.size = Math.max(0, Math.min(16, size));
        this.hollow = hollow;
        this.chain = chain;
    }

    @Override
    public String getBrushId() {
        return "catenary";
    }

    @Override
    public String getDisplayName() {
        return "Catenary Brush (slack " + slack + ")";
    }

    @Override
    public void apply(BrushContext context) {
        if (pattern == null) return;
        BlockPos3i target = context.getTargetPos();
        if (start == null || start.equals(target)) {
            start = target;
            context.sendMessage("§a[Catenary] One end at " + target.getX() + "," + target.getY() + "," + target.getZ()
                + " — click where the other end goes");
            return;
        }
        for (BlockPos3i p : cells(curve(start, target, slack), size, hollow)) {
            if (!context.isWithinBounds(p)) continue;
            Block chosen = pattern.apply(null, p, context.getBlock(p));
            if (chosen != null) context.setBlock(p, chosen);
        }
        start = chain ? target : null;
    }

    /**
     * Points along a chain {@code slack} times the straight distance from {@code a} to
     * {@code b}, hanging between them, at most half a block apart; the first is {@code a}, the
     * last {@code b}. A slack of 1 (or ends straight above one another) is the straight line.
     */
    static List<double[]> curve(BlockPos3i a, BlockPos3i b, double slack) {
        double dx = b.getX() - a.getX(), dy = b.getY() - a.getY(), dz = b.getZ() - a.getZ();
        double dh = Math.sqrt(dx * dx + dz * dz);
        double chord = Math.sqrt(dh * dh + dy * dy);
        double length = chord * slack;
        List<double[]> out = new ArrayList<double[]>();
        if (slack <= 1.0 || dh < 1e-9 || length - chord < 1e-9) {
            int n = Math.max(1, (int) Math.ceil(chord * 2));
            for (int i = 0; i <= n; i++) {
                double t = (double) i / n;
                out.add(new double[]{a.getX() + dx * t, a.getY() + dy * t, a.getZ() + dz * t});
            }
            return out;
        }
        // y = c·cosh((t − t0)/c) + k over the horizontal distance t: sqrt(L² − dy²) = 2c·sinh(dh / 2c)
        // fixes c (the left side is known; the right falls as c grows), then t0 puts the ends at 0 and dh
        double want = Math.sqrt(length * length - dy * dy);
        double lo = dh, hi = dh;
        while (span(lo, dh) <= want) lo /= 2;
        while (span(hi, dh) > want) hi *= 2;
        for (int i = 0; i < 200; i++) {
            double mid = (lo + hi) / 2;
            if (span(mid, dh) > want) lo = mid; else hi = mid;
        }
        double c = (lo + hi) / 2;
        double t0 = dh / 2 - c * atanh(dy / length);
        double s0 = c * Math.sinh(-t0 / c);   // arc length is c·sinh((t − t0)/c) − s0
        double k = -c * Math.cosh(-t0 / c);
        int n = Math.max(1, (int) Math.ceil(length * 2));
        for (int i = 0; i <= n; i++) {
            double s = length * i / n;
            double t = i == n ? dh : t0 + c * asinh((s + s0) / c);
            double y = i == n ? dy : c * Math.cosh((t - t0) / c) + k;
            out.add(new double[]{a.getX() + dx * t / dh, a.getY() + y, a.getZ() + dz * t / dh});
        }
        return out;
    }

    /** 2c·sinh(dh / 2c): the chord of the catenary of parameter c over dh, less its rise. */
    private static double span(double c, double dh) {
        return 2 * c * Math.sinh(dh / (2 * c));
    }

    private static double atanh(double x) {
        return 0.5 * Math.log((1 + x) / (1 - x));
    }

    private static double asinh(double x) {
        return Math.log(x + Math.sqrt(x * x + 1));
    }

    /**
     * The blocks the rope fills: the one each point is in, or with {@code radius} every block
     * whose centre is within that of a point; {@code hollow} keeps only those with a face
     * outside the tube.
     */
    static Set<BlockPos3i> cells(List<double[]> points, int radius, boolean hollow) {
        Set<BlockPos3i> solid = new LinkedHashSet<BlockPos3i>();
        for (double[] p : points) {
            int cx = (int) Math.round(p[0]), cy = (int) Math.round(p[1]), cz = (int) Math.round(p[2]);
            if (radius == 0) {
                solid.add(BlockPos3i.of(cx, cy, cz));
                continue;
            }
            double r2 = (radius + 0.5) * (radius + 0.5);
            for (int x = cx - radius - 1; x <= cx + radius + 1; x++) {
                for (int y = cy - radius - 1; y <= cy + radius + 1; y++) {
                    for (int z = cz - radius - 1; z <= cz + radius + 1; z++) {
                        double ex = x - p[0], ey = y - p[1], ez = z - p[2];
                        if (ex * ex + ey * ey + ez * ez <= r2) solid.add(BlockPos3i.of(x, y, z));
                    }
                }
            }
        }
        if (!hollow || radius == 0) return solid;
        Set<BlockPos3i> shell = new HashSet<BlockPos3i>();
        for (BlockPos3i q : solid) {
            if (!solid.contains(q.add(1, 0, 0)) || !solid.contains(q.add(-1, 0, 0))
                || !solid.contains(q.add(0, 1, 0)) || !solid.contains(q.add(0, -1, 0))
                || !solid.contains(q.add(0, 0, 1)) || !solid.contains(q.add(0, 0, -1))) {
                shell.add(q);
            }
        }
        return shell;
    }

    /** Lets go of a held first end. */
    public void clearStart() {
        start = null;
    }

    @Override
    public int getEstimatedBlockCount() {
        return 64 * (1 + size * size);
    }

    @Override
    public Block getMaterial() {
        return null;
    }

    @Override
    public void setMaterial(Block block) {
        // the pattern decides
    }

    @Override
    public BrushTool copy() {
        CatenaryBrush b = new CatenaryBrush(pattern, slack, size, hollow, chain);
        b.setMask(getMask());
        return b;
    }
}
