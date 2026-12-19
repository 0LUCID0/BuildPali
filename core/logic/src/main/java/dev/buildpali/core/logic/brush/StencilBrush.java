package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Random;

/**
 * FastAsyncWorldEdit's stencil brush: a grey image laid over the disc under the brush decides
 * where the pattern paints the ground's top block — with the chance of the pixel's
 * brightness, or ({@code onlyWhite}) wherever it is at least half white — so the image's
 * shape shows in the terrain's surface.
 */
public class StencilBrush extends AbstractBrush implements BrushTool {

    private final Pattern pattern;
    private final String imageName;
    private final double[][] grey;
    private final boolean onlyWhite;
    private final Random random = new Random();

    public StencilBrush(int radius, Pattern pattern, String imageName, double[][] grey, boolean onlyWhite) {
        if (grey == null || grey.length == 0 || grey[0].length == 0) throw new InputException("msg.parse.image.empty_image", "empty image");
        this.size = Math.max(1, radius);
        this.pattern = pattern;
        this.imageName = imageName;
        this.grey = grey;
        this.onlyWhite = onlyWhite;
    }

    @Override
    public String getBrushId() {
        return "stencil";
    }

    @Override
    public String getDisplayName() {
        return "Stencil Brush (" + imageName + (onlyWhite ? ", white" : "") + ")";
    }

    @Override
    public void apply(BrushContext ctx) {
        if (pattern == null) return;
        BlockPos3i c = ctx.getTargetPos();
        int r = size;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > BlockSampling.reachSquared(r)) continue;
                double g = HeightmapBrush.sampleImage(grey, dx, dz, r, 0);
                if (onlyWhite ? g < 0.5 : random.nextDouble() >= g) continue;
                int x = c.getX() + dx, z = c.getZ() + dz;
                for (int y = c.getY() + r; y >= c.getY() - r; y--) {
                    BlockPos3i p = BlockPos3i.of(x, y, z);
                    Block b = ctx.getBlock(p);
                    if (SculptSnapshot.isAir(b) || !SculptSnapshot.isAir(ctx.getBlock(BlockPos3i.of(x, y + 1, z)))) continue;
                    Block chosen = pattern.apply(null, p, b);
                    if (chosen != null) ctx.setBlock(p, chosen);
                    break;
                }
            }
        }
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
        // the pattern decides
    }

    @Override
    public BrushTool copy() {
        StencilBrush b = new StencilBrush(size, pattern, imageName, grey, onlyWhite);
        b.setMask(getMask());
        return b;
    }
}
