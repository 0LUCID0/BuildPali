package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.concurrent.ThreadLocalRandom;
import dev.buildpali.api.math.MathUtil;


/**
 * Gradient brush - creates smooth transitions between blocks based on distance.
 * Closer to center = block1, farther = block2.
 */
public class GradientBrush extends AbstractBrush implements BrushTool {

    private Block innerBlock;
    private Block outerBlock;

    public GradientBrush(int radius, Block innerBlock, Block outerBlock) {
        this.size = Math.max(1, radius);
        this.innerBlock = innerBlock;
        this.outerBlock = outerBlock;
    }

    @Override
    public String getBrushId() {
        return "gradient";
    }

    @Override
    public String getDisplayName() {
        return "Gradient Brush";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i center = context.getTargetPos();
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        int changed = 0;
        double radiusSq = BlockSampling.reachSquared(size);

        double invSize = 1.0 / size;

        for (int dx = -size; dx <= size; dx++) {
            int px = cx + dx;
            double dxSq = dx * dx;
            for (int dz = -size; dz <= size; dz++) {
                double xzSq = dxSq + dz * dz;
                if (xzSq > radiusSq) continue;
                int pz = cz + dz;
                int maxDy = (int) Math.sqrt(radiusSq - xzSq);

                for (int dy = -maxDy; dy <= maxDy; dy++) {
                    double distSq = xzSq + dy * dy;

                    BlockPos3i pos = BlockPos3i.of(px, cy + dy, pz);
                    if (!context.isWithinBounds(pos)) continue;

                    // Calculate gradient factor (0 = center, 1 = edge)
                    double factor = Math.sqrt(distSq) * invSize;

                    // Add some noise for natural look
                    factor += (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.2;
                    factor = MathUtil.clamp(factor, 0.0, 1.0);

                    // Choose block based on factor
                    Block chosenBlock = factor < 0.5 ? innerBlock : outerBlock;

                    if (chosenBlock != null) {
                        context.setBlock(pos, chosenBlock);
                        changed++;
                    }
                }
            }
        }

        context.sendKey("msg.brush.gradient.done", "count", changed);
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (4.0 / 3.0 * Math.PI * size * size * size);
    }

    @Override
    public Block getMaterial() {
        return innerBlock;
    }

    @Override
    public void setMaterial(Block block) {
        this.innerBlock = block;
    }

    public void setOuterBlock(Block block) {
        this.outerBlock = block;
    }

    public Block getOuterBlock() {
        return outerBlock;
    }

    @Override
    public BrushTool copy() {
        return new GradientBrush(size, innerBlock, outerBlock);
    }
}

