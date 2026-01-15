package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Raise/Lower brush - raises or lowers terrain height.
 * Positive amount raises, negative lowers.
 */
public class RaiseBrush extends AbstractBrush implements BrushTool {

    private int amount; // Positive = raise, Negative = lower
    private Block material;

    public RaiseBrush(int radius, int amount) {
        this.size = Math.max(1, radius);
        this.amount = amount;
    }

    @Override
    public String getBrushId() {
        return amount >= 0 ? "raise" : "lower";
    }

    @Override
    public String getDisplayName() {
        return amount >= 0 ? "Raise Brush" : "Lower Brush";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i center = context.getTargetPos();
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        int changed = 0;
        double radiusSq = size * size;

        for (int dx = -size; dx <= size; dx++) {
            for (int dz = -size; dz <= size; dz++) {
                // Circular check
                if (dx * dx + dz * dz > radiusSq) continue;

                int worldX = cx + dx;
                int worldZ = cz + dz;

                // Find the top solid block at this column
                int topY = cy;
                for (int dy = 5; dy >= -10; dy--) {
                    BlockPos3i checkPos = BlockPos3i.of(worldX, cy + dy, worldZ);
                    if (!context.isWithinBounds(checkPos)) continue;

                    Block block = context.getBlock(checkPos);
                    if (block != null && !block.getId().contains("air")) {
                        topY = cy + dy;
                        break;
                    }
                }

                Block topBlock = context.getBlock(BlockPos3i.of(worldX, topY, worldZ));
                if (topBlock == null || topBlock.getId().contains("air")) {
                    continue; // Skip empty columns
                }

                if (amount > 0) {
                    // Raise: Add blocks on top
                    for (int i = 1; i <= amount; i++) {
                        BlockPos3i newPos = BlockPos3i.of(worldX, topY + i, worldZ);
                        if (context.isWithinBounds(newPos)) {
                            context.setBlock(newPos, topBlock);
                            changed++;
                        }
                    }
                } else {
                    // Lower: Remove blocks from top
                    int removeCount = Math.abs(amount);
                    for (int i = 0; i < removeCount; i++) {
                        BlockPos3i removePos = BlockPos3i.of(worldX, topY - i, worldZ);
                        if (context.isWithinBounds(removePos)) {
                            context.setBlock(removePos, null); // Set to air
                            changed++;
                        }
                    }
                }
            }
        }

        String action = amount > 0 ? "Raised" : "Lowered";
        context.sendMessage(action + " " + changed + " blocks");
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (Math.PI * size * size * Math.abs(amount));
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
        return new RaiseBrush(size, amount);
    }

    public int getAmount() {
        return amount;
    }

    public void setAmount(int amount) {
        this.amount = amount;
    }
}

