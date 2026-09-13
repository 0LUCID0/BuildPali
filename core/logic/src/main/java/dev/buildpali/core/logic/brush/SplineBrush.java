package dev.buildpali.core.logic.brush;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.CurveGenerator;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * FastAsyncWorldEdit's spline brush: joins shapes along a curve. Each click takes the shape under
 * it — blocks like the clicked one, touching, followed one way for up to {@code size} steps (a ring
 * of wool, a row of posts); clicking the same spot again draws, for each point along the shapes, a
 * curve through the matching point of every shape (the i-th of one, the i-th of the next, spread
 * evenly over shapes of different lengths), so the shapes are joined by a smooth skin of the
 * pattern, and starts over. With size 0 each click is just its point: a single curve.
 */
public class SplineBrush extends AbstractBrush implements BrushTool {

    /** Shapes kept at most (the oldest go). */
    static final int MAX_SHAPES = 15;

    /** The 26 neighbours, faces first, then edges, then corners: a traced line keeps to faces where it can. */
    private static final int[][] NEIGHBOURS;

    static {
        List<int[]> faces = new ArrayList<int[]>(), edges = new ArrayList<int[]>(), corners = new ArrayList<int[]>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int n = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                    if (n == 1) faces.add(new int[]{dx, dy, dz});
                    else if (n == 2) edges.add(new int[]{dx, dy, dz});
                    else if (n == 3) corners.add(new int[]{dx, dy, dz});
                }
            }
        }
        List<int[]> all = new ArrayList<int[]>(faces);
        all.addAll(edges);
        all.addAll(corners);
        NEIGHBOURS = all.toArray(new int[0][]);
    }

    private final Pattern pattern;
    private final List<List<BlockPos3i>> shapes = new ArrayList<List<BlockPos3i>>();
    private BlockPos3i last;

    public SplineBrush(Pattern pattern, int size) {
        this.pattern = pattern;
        this.size = Math.max(0, Math.min(64, size));
    }

    @Override
    public String getBrushId() {
        return "spline";
    }

    @Override
    public String getDisplayName() {
        return "Spline Brush";
    }

    /** What is at a place. */
    interface Blocks {
        Block at(BlockPos3i p);
    }

    @Override
    public void apply(final BrushContext context) {
        if (pattern == null) return;
        BlockPos3i t = context.getTargetPos();
        if (last != null && last.equals(t)) {
            build(context);
            return;
        }
        List<BlockPos3i> shape = trace(new Blocks() {
            @Override
            public Block at(BlockPos3i p) {
                return context.getBlock(p);
            }
        }, t, size);
        shapes.add(shape);
        if (shapes.size() > MAX_SHAPES) shapes.remove(0);
        last = t;
        context.sendMessage("§a[Spline] Shape " + shapes.size() + " (" + shape.size()
            + " blocks) — click the same spot again to join them");
    }

    /** From {@code start}, the touching blocks of its kind, followed one way, at most {@code steps} more. */
    static List<BlockPos3i> trace(Blocks world, BlockPos3i start, int steps) {
        List<BlockPos3i> out = new ArrayList<BlockPos3i>();
        out.add(start);
        Block first = world.at(start);
        String id = first == null ? null : first.getId();
        if (steps <= 0 || id == null || id.endsWith(":air") || id.equals("air")) return out;
        Set<BlockPos3i> seen = new HashSet<BlockPos3i>(out);
        BlockPos3i cur = start;
        for (int s = 0; s < steps; s++) {
            BlockPos3i next = null;
            for (int[] d : NEIGHBOURS) {
                BlockPos3i n = BlockPos3i.of(cur.getX() + d[0], cur.getY() + d[1], cur.getZ() + d[2]);
                if (seen.contains(n)) continue;
                Block b = world.at(n);
                if (b != null && id.equals(b.getId())) {
                    next = n;
                    break;
                }
            }
            if (next == null) break;
            seen.add(next);
            out.add(next);
            cur = next;
        }
        return out;
    }

    /** Every curve's blocks: through the i-th point of each shape, for i along the longest. */
    static Set<BlockPos3i> joins(List<List<BlockPos3i>> shapes) {
        int longest = 0;
        for (List<BlockPos3i> s : shapes) longest = Math.max(longest, s.size());
        Set<BlockPos3i> out = new LinkedHashSet<BlockPos3i>();
        for (int i = 0; i < longest; i++) {
            List<BlockPos3i> nodes = new ArrayList<BlockPos3i>();
            for (List<BlockPos3i> s : shapes) nodes.add(s.get((int) ((long) i * s.size() / longest)));
            out.addAll(CurveGenerator.catmullRom(nodes, 0, 0));
        }
        return out;
    }

    private void build(BrushContext context) {
        List<List<BlockPos3i>> taken = new ArrayList<List<BlockPos3i>>(shapes);
        shapes.clear();
        last = null;
        if (taken.size() < 2) {
            context.sendMessage("§c[Spline] Join needs two shapes or more: click another first");
            return;
        }
        for (BlockPos3i p : joins(taken)) {
            if (!context.isWithinBounds(p)) continue;
            Block chosen = pattern.apply(null, p, context.getBlock(p));
            if (chosen != null) context.setBlock(p, chosen);
        }
    }

    /** Forgets the shapes clicked so far. */
    public void clearShapes() {
        shapes.clear();
        last = null;
    }

    @Override
    public int getEstimatedBlockCount() {
        return 64 * Math.max(1, size);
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
        SplineBrush b = new SplineBrush(pattern, size);
        b.setMask(getMask());
        return b;
    }
}
