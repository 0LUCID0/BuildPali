package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * FastAsyncWorldEdit's recursive brush: every block connected to the clicked one (through
 * faces) that is the same block, within the brush's radius, becomes the pattern — a whole
 * wall, floor or vein at once, and nothing that merely touches it.
 */
public class RecursiveBrush extends AbstractBrush implements BrushTool {

    /** The most blocks one dab changes. */
    public static final int MAX_BLOCKS = 200_000;

    private static final int[][] FACES = SculptSnapshot.FACES;

    private final Pattern pattern;

    public RecursiveBrush(int radius, Pattern pattern) {
        this.size = Math.max(1, radius);
        this.pattern = pattern;
    }

    @Override
    public String getBrushId() {
        return "recursive";
    }

    @Override
    public String getDisplayName() {
        return "Recursive Brush";
    }

    @Override
    public void apply(BrushContext ctx) {
        if (pattern == null) return;
        BlockPos3i start = ctx.getTargetPos();
        Block first = ctx.getBlock(start);
        if (SculptSnapshot.isAir(first)) return;
        String id = first.getId();
        long r2 = BlockSampling.reachSquared(size);
        Set<BlockPos3i> seen = new HashSet<BlockPos3i>();
        ArrayDeque<BlockPos3i> queue = new ArrayDeque<BlockPos3i>();
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty() && seen.size() <= MAX_BLOCKS) {
            BlockPos3i p = queue.poll();
            Block current = ctx.getBlock(p);
            Block chosen = pattern.apply(null, p, current);
            if (chosen != null) ctx.setBlock(p, chosen);
            for (int[] f : FACES) {
                BlockPos3i n = BlockPos3i.of(p.getX() + f[0], p.getY() + f[1], p.getZ() + f[2]);
                long dx = n.getX() - start.getX(), dy = n.getY() - start.getY(), dz = n.getZ() - start.getZ();
                if (dx * dx + dy * dy + dz * dz > r2 || seen.contains(n) || !ctx.isWithinBounds(n)) continue;
                Block b = ctx.getBlock(n);
                if (b == null || !id.equals(b.getId())) continue;
                seen.add(n);
                queue.add(n);
            }
        }
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) ((4.0 / 3.0) * Math.PI * size * size * size);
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
        RecursiveBrush b = new RecursiveBrush(size, pattern);
        b.setMask(getMask());
        return b;
    }
}
