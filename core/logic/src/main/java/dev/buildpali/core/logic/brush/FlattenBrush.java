package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Flatten brush — levels terrain to the clicked Y within a circular radius.
 *
 * <p>For every column inside the radius the top solid block is found; anything
 * above the target level is cut away and anything below is filled up with that
 * column's own surface material, so the result keeps the local palette instead
 * of stamping a single block type.</p>
 *
 * <p>{@code depth} bounds how far above/below the target level the brush is
 * willing to work, which keeps a stray click on a cliff from carving a crater.</p>
 */
public class FlattenBrush extends AbstractBrush implements BrushTool {

    /** How far above/below the target level the brush may cut or fill. */
    private int depth;
    private Block material;

    public FlattenBrush(int radius, int depth) {
        this.size = Math.max(1, radius);
        this.depth = Math.max(1, depth);
    }

    @Override
    public String getBrushId() {
        return "flatten";
    }

    @Override
    public String getDisplayName() {
        return "Flatten Brush";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i center = context.getTargetPos();
        int cx = center.getX();
        int targetY = center.getY();
        int cz = center.getZ();

        int changed = 0;
        double radiusSq = (double) size * size;

        for (int dx = -size; dx <= size; dx++) {
            for (int dz = -size; dz <= size; dz++) {
                if (dx * dx + dz * dz > radiusSq) continue;

                int worldX = cx + dx;
                int worldZ = cz + dz;

                // Find this column's surface, searching from depth above the target down.
                int topY = Integer.MIN_VALUE;
                Block topBlock = null;
                for (int y = targetY + depth; y >= targetY - depth; y--) {
                    BlockPos3i checkPos = BlockPos3i.of(worldX, y, worldZ);
                    if (!context.isWithinBounds(checkPos)) continue;
                    Block block = context.getBlock(checkPos);
                    if (block != null && !Block.isAirId(block.getId())) {
                        topY = y;
                        topBlock = block;
                        break;
                    }
                }
                if (topBlock == null) continue; // nothing to work with in this column

                if (topY > targetY) {
                    // Cut everything above the target level away.
                    for (int y = topY; y > targetY; y--) {
                        BlockPos3i pos = BlockPos3i.of(worldX, y, worldZ);
                        if (context.isWithinBounds(pos)) {
                            context.setBlock(pos, null); // air
                            changed++;
                        }
                    }
                } else if (topY < targetY) {
                    // Fill up to the target level using the column's own surface block.
                    for (int y = topY + 1; y <= targetY; y++) {
                        BlockPos3i pos = BlockPos3i.of(worldX, y, worldZ);
                        if (context.isWithinBounds(pos)) {
                            context.setBlock(pos, topBlock);
                            changed++;
                        }
                    }
                }
            }
        }

        context.sendKey("msg.brush.flatten.done", "count", changed);
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (Math.PI * size * size * depth);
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
        return new FlattenBrush(size, depth);
    }

    public int getDepth() {
        return depth;
    }

    public void setDepth(int depth) {
        this.depth = Math.max(1, depth);
    }
}
