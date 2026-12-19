package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.expression.DeformExpression;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * WorldEdit's deform brush: the {@link DeformExpression} moves each point of the sphere — in
 * the sphere's unit cube, the centre 0 and the radius 1 — and the block there takes the block
 * at the moved point. "y-=0.2" (WorldEdit's default) lifts what is under the brush by a fifth
 * of its radius; "x*=0.8;z*=0.8" pulls the surroundings in. All sources are read before any
 * block is written.
 */
public class DeformBrush extends AbstractBrush implements BrushTool {

    public static final String DEFAULT = "y-=0.2";

    private final DeformExpression deform;

    /** @throws IllegalArgumentException for an expression that isn't a deform */
    public DeformBrush(int radius, String expression) {
        this.size = Math.max(1, radius);
        this.deform = DeformExpression.parse(expression == null || expression.trim().isEmpty() ? DEFAULT : expression);
    }

    @Override
    public String getBrushId() {
        return "deform";
    }

    @Override
    public String getDisplayName() {
        return "Deform Brush (" + deform + ")";
    }

    @Override
    public void apply(BrushContext ctx) {
        BlockPos3i c = ctx.getTargetPos();
        double r2 = BlockSampling.reachSquared(size);
        Map<BlockPos3i, Block> writes = new LinkedHashMap<BlockPos3i, Block>();
        double[] p = new double[3];
        for (int x = -size; x <= size; x++) {
            for (int y = -size; y <= size; y++) {
                for (int z = -size; z <= size; z++) {
                    if ((double) x * x + (double) y * y + (double) z * z > r2) continue;
                    BlockPos3i at = BlockPos3i.of(c.getX() + x, c.getY() + y, c.getZ() + z);
                    if (!ctx.isWithinBounds(at)) continue;
                    p[0] = (double) x / size; p[1] = (double) y / size; p[2] = (double) z / size;
                    try {
                        deform.apply(p);
                    } catch (RuntimeException e) {
                        continue;
                    }
                    BlockPos3i from = BlockPos3i.of(c.getX() + (int) Math.round(p[0] * size),
                        c.getY() + (int) Math.round(p[1] * size), c.getZ() + (int) Math.round(p[2] * size));
                    if (from.equals(at)) continue;
                    writes.put(at, ctx.isWithinBounds(from) ? ctx.getBlock(from) : null);
                }
            }
        }
        for (Map.Entry<BlockPos3i, Block> e : writes.entrySet()) {
            Block now = ctx.getBlock(e.getKey());
            if (SculptSnapshot.same(now, e.getValue())) continue;
            ctx.setBlock(e.getKey(), SculptSnapshot.isAir(e.getValue()) ? null : e.getValue());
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
        // moves what is there
    }

    @Override
    public BrushTool copy() {
        DeformBrush b = new DeformBrush(size, deform.toString());
        b.setMask(getMask());
        return b;
    }
}
