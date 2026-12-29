package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.ImagePalette;
import dev.buildpali.core.logic.edit.paint.BlockPicture;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * FastAsyncWorldEdit's image brush: a picture painted onto the ground. The picture is
 * stretched over the brush's disc; in each column the surface block (the one nearest the
 * clicked height with nothing solid on it) becomes the concrete, wool or terracotta
 * {@link BlockPicture} gives its cell. See-through pixels leave their column alone.
 */
public class ImageBrush extends AbstractBrush implements BrushTool {

    private final String image;
    private final int[][] argb;
    private final BlockPicture.Mixing mixing;
    private final Predicate<String> named;
    /** The picture at the brush's size, kept for the next dab while size and palette stay. */
    private String[][] blockIds;
    private int blockIdsSpan;
    private Map<String, Integer> blockIdsPalette;

    /**
     * @param argb  argb[x][y] of the picture
     * @param named the building blocks to paint with, or null for the picture blocks
     */
    public ImageBrush(int radius, String image, int[][] argb, BlockPicture.Mixing mixing, Predicate<String> named) {
        this.size = Math.max(1, radius);
        this.image = image;
        this.argb = argb;
        this.mixing = mixing;
        this.named = named;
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
        Map<String, Integer> palette = ImagePalette.colorsFor(context.getPlayerId(), named);
        if (palette.isEmpty()) return;
        String[][] picture = picture(2 * size + 1, palette);
        Map<String, Block> blocks = new HashMap<String, Block>();
        for (int dx = -size; dx <= size; dx++) {
            for (int dz = -size; dz <= size; dz++) {
                if (dx * dx + dz * dz > size * size) continue;
                String id = picture[dx + size][dz + size];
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

    /**
     * What a dab of {@code playerId}'s paints, from above with north at the top: a line a row, each cell its block's
     * colour as RRGGBB, "------" for one left alone. A dab wider than {@code maxSide} shows every n-th cell. Empty when
     * no block may be used.
     */
    public List<String> preview(String playerId, int maxSide) {
        Map<String, Integer> palette = ImagePalette.colorsFor(playerId, named);
        if (palette.isEmpty() || argb == null || argb.length == 0 || argb[0].length == 0) return Collections.emptyList();
        int span = 2 * size + 1, every = (span + maxSide - 1) / maxSide;
        String[][] picture = picture(span, palette);
        List<String> rows = new ArrayList<String>();
        for (int z = 0; z < span; z += every) {
            StringBuilder row = new StringBuilder();
            for (int x = 0; x < span; x += every) {
                boolean painted = picture[x][z] != null && (x - size) * (x - size) + (z - size) * (z - size) <= size * size;
                row.append(painted ? String.format("%06x", palette.get(picture[x][z])) : "------");
            }
            rows.add(row.toString());
        }
        return rows;
    }

    private synchronized String[][] picture(int span, Map<String, Integer> palette) {
        if (blockIds == null || blockIdsSpan != span || !palette.equals(blockIdsPalette)) {
            blockIds = BlockPicture.of(argb, span, span, mixing, palette);
            blockIdsSpan = span;
            blockIdsPalette = palette;
        }
        return blockIds;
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
        ImageBrush b = new ImageBrush(size, image, argb, mixing, named);
        b.setMask(getMask());
        return b;
    }
}
