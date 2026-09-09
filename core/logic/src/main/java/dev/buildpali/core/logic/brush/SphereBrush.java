package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Sphere brush - fills blocks within a spherical radius.
 *
 * <p>Creates a sphere of blocks centered at the target position.
 * Supports both solid and hollow modes.</p>
 *
 * @author BuildPali
 */
public class SphereBrush extends AbstractBrush implements BrushTool {

    private Block material;
    private boolean hollow;

    /**
     * Creates a new sphere brush.
     *
     * @param radius the sphere radius
     * @param material the block to place
     * @param hollow whether to create a hollow sphere
     */
    public SphereBrush(int radius, Block material, boolean hollow) {
        this.size = Math.max(1, radius);
        this.material = material;
        this.hollow = hollow;
    }

    /**
     * Creates a solid sphere brush.
     */
    public SphereBrush(int radius, Block material) {
        this(radius, material, false);
    }

    @Override
    public String getBrushId() {
        return hollow ? "hollow_sphere" : "sphere";
    }

    @Override
    public String getDisplayName() {
        return hollow ? "Hollow Sphere Brush" : "Sphere Brush";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i center = context.getTargetPos();
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        double radiusSq = size * size;
        double innerRadiusSq = hollow ? (size - 1) * (size - 1) : -1;

        // Iterate through bounding box with dx -> dz -> dy and column pruning
        for (int x = -size; x <= size; x++) {
            double x2 = (double) x * x;
            for (int z = -size; z <= size; z++) {
                double xzSq = x2 + (double) z * z;
                if (xzSq > radiusSq) continue; // Column pruning: 21.5% skip

                if (!hollow) {
                    int maxY = (int) Math.sqrt(radiusSq - xzSq);
                    for (int y = -maxY; y <= maxY; y++) {
                        BlockPos3i pos = BlockPos3i.of(cx + x, cy + y, cz + z);
                        if (context.isWithinBounds(pos)) {
                            context.setBlock(pos);
                        }
                    }
                } else {
                    for (int y = -size; y <= size; y++) {
                        double distSq = xzSq + (double) y * y;
                        if (distSq <= radiusSq && distSq >= innerRadiusSq) {
                            BlockPos3i pos = BlockPos3i.of(cx + x, cy + y, cz + z);
                            if (context.isWithinBounds(pos)) {
                                context.setBlock(pos);
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    public int getEstimatedBlockCount() {
        if (hollow) {
            // Surface area approximation: 4 * pi * r^2
            return (int) (4 * Math.PI * size * size);
        } else {
            // Volume: (4/3) * pi * r^3
            return (int) ((4.0 / 3.0) * Math.PI * size * size * size);
        }
    }

    @Override
    public Block getMaterial() {
        return material;
    }

    @Override
    public void setMaterial(Block block) {
        this.material = block;
    }

    public boolean isHollow() {
        return hollow;
    }

    public void setHollow(boolean hollow) {
        this.hollow = hollow;
    }

    @Override
    public BrushTool copy() {
        return new SphereBrush(size, material, hollow);
    }

    @Override
    public String toString() {
        return String.format("SphereBrush[r=%d, hollow=%s, material=%s]",
            size, hollow, material);
    }
}

