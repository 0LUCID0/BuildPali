package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.SnowSmoother;

/**
 * WorldEdit's snowsmooth brush: {@link SnowSmoother} over the disc under the brush, the
 * brush's radius up and down from the clicked block. Snow lies on any block that isn't air,
 * a liquid, a plant or snow itself (the brush can't see block shapes; the region command
 * asks the platform).
 */
public class SnowSmoothBrush extends AbstractBrush implements BrushTool {

    private final int iterations;
    private final int maxStack;

    /** @param iterations smoothing passes (1-10); @param maxStack full snow blocks allowed under the top layer */
    public SnowSmoothBrush(int radius, int iterations, int maxStack) {
        this.size = Math.max(1, radius);
        this.iterations = Math.max(1, Math.min(10, iterations));
        this.maxStack = Math.max(0, Math.min(8, maxStack));
    }

    @Override
    public String getBrushId() {
        return "snowsmooth";
    }

    @Override
    public String getDisplayName() {
        return "Snow Smooth Brush";
    }

    @Override
    public void apply(final BrushContext ctx) {
        final BlockPos3i c = ctx.getTargetPos();
        final int r = size;
        SnowSmoother.smooth(
            (x, y, z) -> {
                BlockPos3i p = BlockPos3i.of(x, y, z);
                return ctx.isWithinBounds(p) ? ctx.getBlock(p) : null;
            },
            BlockPos3i.of(c.getX() - r, c.getY() - r, c.getZ() - r),
            BlockPos3i.of(c.getX() + r, c.getY() + r, c.getZ() + r),
            (x, z) -> (long) (x - c.getX()) * (x - c.getX()) + (long) (z - c.getZ()) * (z - c.getZ()) <= BlockSampling.reachSquared(r),
            SnowSmoothBrush::holdsSnow, iterations, maxStack,
            (p, b) -> ctx.setBlock(p, b));   // null: air
    }

    static boolean holdsSnow(Block b) {
        if (b == null || b.getId() == null) return false;
        String id = b.getId();
        return !(id.endsWith("air") || id.endsWith(":water") || id.endsWith(":lava") || id.endsWith(":snow")
            || id.endsWith("grass") || id.endsWith("fern") || id.endsWith("flower") || id.endsWith("_sapling")
            || id.endsWith("torch") || id.endsWith("_carpet") || id.endsWith("_slab") && "bottom".equals(prop(b, "type")));
    }

    private static String prop(Block b, String key) {
        return b.getProperties() == null ? null : b.getProperties().get(key);
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (Math.PI * size * size);
    }

    @Override
    public Block getMaterial() {
        return null;
    }

    @Override
    public void setMaterial(Block block) {
        // works on the snow that is there
    }

    @Override
    public BrushTool copy() {
        SnowSmoothBrush b = new SnowSmoothBrush(size, iterations, maxStack);
        b.setMask(getMask());
        return b;
    }
}
