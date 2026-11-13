package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.Arrays;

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
        int sizeSq = size * size;
        int[] heightMap = new int[diameter * diameter];
        Arrays.fill(heightMap, Integer.MIN_VALUE);

        // Scan for heights
        for (int dx = -size; dx <= size; dx++) {
            int dxSq = dx * dx;
            int row = (dx + size) * diameter;
            for (int dz = -size; dz <= size; dz++) {
                if (dxSq + dz * dz > sizeSq) continue; // Circular brush check

                // Find highest solid block in a column (search up to 10 blocks up/down)
                for (int dy = 5; dy >= -5; dy--) {
                    BlockPos3i pos = BlockPos3i.of(cx + dx, cy + dy, cz + dz);
                    Block block = context.getBlock(pos);
                    if (block != null && !Block.isAirId(block.getId())) {
                        heightMap[row + (dz + size)] = cy + dy;
                        break;
                    }
                }
            }
        }

        // Apply smoothing
        int[] newHeightMap = new int[diameter * diameter];
        for (int x = 0; x < diameter; x++) {
            int row = x * diameter;
            for (int z = 0; z < diameter; z++) {
                int oldH = heightMap[row + z];
                if (oldH == Integer.MIN_VALUE) continue;

                int sum = 0;
                int count = 0;
                for (int dx = -1; dx <= 1; dx++) {
                    int nx = x + dx;
                    if (nx < 0 || nx >= diameter) continue;
                    int nRow = nx * diameter;
                    for (int dz = -1; dz <= 1; dz++) {
                        int nz = z + dz;
                        if (nz < 0 || nz >= diameter) continue;
                        int nh = heightMap[nRow + nz];
                        if (nh != Integer.MIN_VALUE) {
                            sum += nh;
                            count++;
                        }
                    }
                }
                newHeightMap[row + z] = count > 0 ? sum / count : oldH;
            }
        }

        // Apply height changes
        int changed = 0;
        for (int x = 0; x < diameter; x++) {
            int row = x * diameter;
            for (int z = 0; z < diameter; z++) {
                int oldHeight = heightMap[row + z];
                if (oldHeight == Integer.MIN_VALUE) continue;

                int newHeight = newHeightMap[row + z];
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

        context.sendKey("msg.brush.smooth.done", "count", changed);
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

