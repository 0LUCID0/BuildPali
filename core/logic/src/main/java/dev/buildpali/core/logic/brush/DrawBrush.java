package dev.buildpali.core.logic.brush;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/**
 * Freehand draw (Axiom's): drag across the world and the pattern follows the cursor, in air
 * only (it draws on things, never into them). Drags arrive as separate dabs a few blocks
 * apart, so each dab joins the nearest point of the same stroke — one placed within
 * {@link #JOIN_MS} and {@link #JOIN_DISTANCE} blocks — with a line. Radius 1 is a line one
 * block thick.
 */
public class DrawBrush extends AbstractBrush implements BrushTool {

    /** A dab this soon after another continues its stroke. */
    public static final long JOIN_MS = 700;
    /** Farther than this is a new stroke (or another mirror image), not a gap to fill. */
    public static final int JOIN_DISTANCE = 12;

    private final Pattern pattern;
    /** Recent dabs of this stroke: {x, y, z, time}. Kept few; mirror images each get theirs. */
    private final Deque<long[]> recent = new ArrayDeque<long[]>();

    public DrawBrush(int radius, Pattern pattern) {
        this.size = Math.max(1, radius);
        this.pattern = pattern;
    }

    @Override
    public String getBrushId() {
        return "draw";
    }

    @Override
    public String getDisplayName() {
        return "Freehand Draw";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i to = context.getTargetPos();
        long now = System.currentTimeMillis();
        long[] from = null;
        double best = Double.MAX_VALUE;
        for (Iterator<long[]> it = recent.iterator(); it.hasNext(); ) {
            long[] d = it.next();
            if (now - d[3] > JOIN_MS) { it.remove(); continue; }
            double dist = Math.sqrt(sq(d[0] - to.getX()) + sq(d[1] - to.getY()) + sq(d[2] - to.getZ()));
            if (dist <= JOIN_DISTANCE && dist < best) { best = dist; from = d; }
        }
        int t = size - 1;
        if (from == null) {
            stamp(context, to.getX(), to.getY(), to.getZ(), t);
        } else {
            long dx = to.getX() - from[0], dy = to.getY() - from[1], dz = to.getZ() - from[2];
            long steps = Math.max(1, Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))));
            for (long i = 0; i <= steps; i++) {
                stamp(context,
                    (int) Math.round(from[0] + dx * (double) i / steps),
                    (int) Math.round(from[1] + dy * (double) i / steps),
                    (int) Math.round(from[2] + dz * (double) i / steps), t);
            }
            recent.remove(from);
        }
        recent.addLast(new long[]{to.getX(), to.getY(), to.getZ(), now});
        while (recent.size() > 8) recent.removeFirst();
    }

    private void stamp(BrushContext context, int cx, int cy, int cz, int t) {
        double t2 = (double) t * t + 0.25;
        for (int x = -t; x <= t; x++) {
            for (int y = -t; y <= t; y++) {
                for (int z = -t; z <= t; z++) {
                    if ((double) x * x + (double) y * y + (double) z * z > t2) continue;
                    BlockPos3i p = BlockPos3i.of(cx + x, cy + y, cz + z);
                    if (!context.isWithinBounds(p)) continue;
                    if (!SculptSnapshot.isAir(context.getBlock(p))) continue;
                    Block b = pattern.apply(null, p, null);
                    if (b != null) context.setBlock(p, b);
                }
            }
        }
    }

    private static double sq(double v) {
        return v * v;
    }

    @Override
    public int getEstimatedBlockCount() {
        return Math.max(1, size * size * size);
    }

    @Override
    public Block getMaterial() {
        return null;
    }

    @Override
    public void setMaterial(Block block) {
        // the pattern is the material
    }

    @Override
    public BrushTool copy() {
        return new DrawBrush(size, pattern);
    }
}
