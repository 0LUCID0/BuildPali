package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Paint brush — recolours only the exposed surface inside the radius.
 *
 * <p>Unlike {@link SphereBrush}, which fills a volume, this touches a block
 * only when it is already solid <em>and</em> has at least one air-facing side.
 * Painting a hillside therefore re-skins the visible surface without burying
 * the interior or adding volume, which is how the surface-paint brush behaves
 * in dedicated building tools.</p>
 */
public class PaintBrush extends AbstractBrush implements BrushTool {

    private Block material;

    public PaintBrush(int radius, Block material) {
        this.size = Math.max(1, radius);
        this.material = material;
    }

    @Override
    public String getBrushId() {
        return "paint";
    }

    @Override
    public String getDisplayName() {
        return "Paint Brush";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i center = context.getTargetPos();
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        double radiusSq = BlockSampling.reachSquared(size);
        int painted = 0;

        for (int dx = -size; dx <= size; dx++) {
            double x2 = (double) dx * dx;
            for (int dz = -size; dz <= size; dz++) {
                double xzSq = x2 + (double) dz * dz;
                if (xzSq > radiusSq) continue;
                for (int dy = -size; dy <= size; dy++) {
                    if (xzSq + (double) dy * dy > radiusSq) continue;

                    BlockPos3i pos = BlockPos3i.of(cx + dx, cy + dy, cz + dz);
                    if (!context.isWithinBounds(pos)) continue;

                    Block current = context.getBlock(pos);
                    if (current == null || Block.isAirId(current.getId())) continue;
                    if (!isExposed(context, pos)) continue;

                    context.setBlock(pos, material);
                    painted++;
                }
            }
        }

        context.sendKey("msg.brush.paint.done", "count", painted);
    }

    /** True when at least one of the six neighbours is air (or out of bounds). */
    private static boolean isExposed(BrushContext context, BlockPos3i pos) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        return isAirAt(context, x + 1, y, z)
            || isAirAt(context, x - 1, y, z)
            || isAirAt(context, x, y + 1, z)
            || isAirAt(context, x, y - 1, z)
            || isAirAt(context, x, y, z + 1)
            || isAirAt(context, x, y, z - 1);
    }

    private static boolean isAirAt(BrushContext context, int x, int y, int z) {
        BlockPos3i p = BlockPos3i.of(x, y, z);
        if (!context.isWithinBounds(p)) return true; // edge of the world counts as exposed
        Block b = context.getBlock(p);
        return b == null || Block.isAirId(b.getId());
    }

    @Override
    public int getEstimatedBlockCount() {
        // Surface of a sphere rather than its volume.
        return (int) (4 * Math.PI * size * size);
    }

    @Override
    public Block getMaterial() {
        return material;
    }

    @Override
    public void setMaterial(Block block) {
        this.material = block;
    }

    @Override
    public BrushTool copy() {
        return new PaintBrush(size, material);
    }
}
