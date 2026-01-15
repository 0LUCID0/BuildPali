package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Smooth brush - smooths terrain in the target area.
 * Averages the height of blocks within the radius.
 */
public class SmoothBrush extends AbstractBrush implements BrushTool {

    private Block material;

    public SmoothBrush(int radius) {
        this.size = Math.max(1, radius);
    }

    @Override
    public String getBrushId() {
        return "smooth";
    }

    @Override
    public String getDisplayName() {
        return "Smooth Brush";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i center = context.getTargetPos();
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        // Build height map
        int diameter = size * 2 + 1;
        int[][] heightMap = new int[diameter][diameter];
        boolean[][] valid = new boolean[diameter][diameter];

        // Scan for heights
        for (int dx = -size; dx <= size; dx++) {
            for (int dz = -size; dz <= size; dz++) {
                // Find highest solid block in a column (search up to 10 blocks up/down)
                for (int dy = 5; dy >= -5; dy--) {
                    BlockPos3i pos = BlockPos3i.of(cx + dx, cy + dy, cz + dz);
                    Block block = context.getBlock(pos);
                    if (block != null && !block.getId().contains("air")) {
                        heightMap[dx + size][dz + size] = cy + dy;
                        valid[dx + size][dz + size] = true;
                        break;
                    }
                }
            }
        }

        // Apply Gaussian smoothing
        int[][] newHeightMap = new int[diameter][diameter];
        for (int x = 0; x < diameter; x++) {
            for (int z = 0; z < diameter; z++) {
                if (!valid[x][z]) continue;

                int sum = 0;
                int count = 0;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        int nx = x + dx;
                        int nz = z + dz;
                        if (nx >= 0 && nx < diameter && nz >= 0 && nz < diameter && valid[nx][nz]) {
                            sum += heightMap[nx][nz];
                            count++;
                        }
                    }
                }
                newHeightMap[x][z] = count > 0 ? sum / count : heightMap[x][z];
            }
        }

        // Apply height changes
        int changed = 0;
        for (int x = 0; x < diameter; x++) {
            for (int z = 0; z < diameter; z++) {
                if (!valid[x][z]) continue;

                int oldHeight = heightMap[x][z];
                int newHeight = newHeightMap[x][z];

                int worldX = cx + (x - size);
                int worldZ = cz + (z - size);

                if (newHeight > oldHeight) {
                    // Raise terrain
                    Block topBlock = context.getBlock(BlockPos3i.of(worldX, oldHeight, worldZ));
                    for (int y = oldHeight + 1; y <= newHeight; y++) {
                        if (context.isWithinBounds(BlockPos3i.of(worldX, y, worldZ))) {
                            context.setBlock(BlockPos3i.of(worldX, y, worldZ), topBlock);
                            changed++;
                        }
                    }
                } else if (newHeight < oldHeight) {
                    // Lower terrain
                    for (int y = oldHeight; y > newHeight; y--) {
                        if (context.isWithinBounds(BlockPos3i.of(worldX, y, worldZ))) {
                            context.setBlock(BlockPos3i.of(worldX, y, worldZ), null); // Air
                            changed++;
                        }
                    }
                }
            }
        }

        context.sendMessage("Smoothed " + changed + " blocks");
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (Math.PI * size * size);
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
        return new SmoothBrush(size);
    }
}

