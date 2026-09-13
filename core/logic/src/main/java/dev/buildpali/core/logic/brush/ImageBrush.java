package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.ImagePalette;

import java.util.HashMap;
import java.util.Map;

/**
 * FastAsyncWorldEdit's image brush: a picture painted onto the ground. The picture is
 * stretched over the brush's disc; in each column the surface block (the one nearest the
 * clicked height with nothing solid on it) becomes the concrete, wool or terracotta nearest
 * its pixel's colour. See-through pixels leave their column alone.
 */
public class ImageBrush extends AbstractBrush implements BrushTool {

    private final String image;
    private final int[][] argb;

    /** @param argb argb[x][y] of the picture */
    public ImageBrush(int radius, String image, int[][] argb) {
        this.size = Math.max(1, radius);
        this.image = image;
        this.argb = argb;
    }

    @Override
    public String getBrushId() {
        return "image";
    }

    @Override
    public String getDisplayName() {
        return "Image Brush (" + image + ")";
    }

    @Override
    public void apply(final BrushContext context) {
        if (argb == null || argb.length == 0 || argb[0].length == 0) return;
        BlockPos3i c = context.getTargetPos();
        SurfaceSplineBrush.Ground ground = new SurfaceSplineBrush.Ground() {
            @Override
            public Block at(int x, int y, int z) {
                return context.getBlock(BlockPos3i.of(x, y, z));
            }
        };
        int w = argb.length, h = argb[0].length, span = 2 * size + 1;
        Map<String, Block> blocks = new HashMap<String, Block>();
        for (int dx = -size; dx <= size; dx++) {
            for (int dz = -size; dz <= size; dz++) {
                if (dx * dx + dz * dz > size * size) continue;
                int px = Math.min(w - 1, (dx + size) * w / span), py = Math.min(h - 1, (dz + size) * h / span);
                String id = ImagePalette.forPixel(argb[px][py], context.getPlayerId());
                if (id == null) continue;
                Integer y = SurfaceSplineBrush.surfaceNear(ground, c.getX() + dx, c.getY(), c.getZ() + dz);
                if (y == null) continue;
                BlockPos3i p = BlockPos3i.of(c.getX() + dx, y, c.getZ() + dz);
                if (!context.isWithinBounds(p)) continue;
                Block b = blocks.get(id);
                if (b == null) {
                    b = new SimpleBlock(id);
                    blocks.put(id, b);
                }
                context.setBlock(p, b);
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
        // the picture decides
    }

    @Override
    public BrushTool copy() {
        ImageBrush b = new ImageBrush(size, image, argb);
        b.setMask(getMask());
        return b;
    }
}
