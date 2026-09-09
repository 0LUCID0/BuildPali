package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Cylinder brush - fills blocks in a cylindrical shape.
 *
 * <p>Creates a vertical cylinder centered at the target position.
 * Supports both solid and hollow modes.</p>
 */
public class CylinderBrush extends AbstractBrush implements BrushTool {

    private int height;
    private Block material;
    private boolean hollow;

    /**
     * Creates a new cylinder brush.
     *
     * @param radius the cylinder radius (XZ plane)
     * @param height the cylinder height (Y axis)
     * @param material the block to place
     * @param hollow whether to create a hollow cylinder
     */
    public CylinderBrush(int radius, int height, Block material, boolean hollow) {
        this.size = Math.max(1, radius);
        this.height = Math.max(1, height);
        this.material = material;
        this.hollow = hollow;
    }

    /**
     * Creates a solid cylinder brush.
     */
    public CylinderBrush(int radius, int height, Block material) {
        this(radius, height, material, false);
    }

    @Override
    public String getBrushId() {
        return hollow ? "hollow_cylinder" : "cylinder";
    }

    @Override
    public String getDisplayName() {
        return hollow ? "Hollow Cylinder Brush" : "Cylinder Brush";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i center = context.getTargetPos();
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        double radiusSq = size * size;
        double innerRadiusSq = hollow ? (size - 1) * (size - 1) : -1;

        // Center the height on target position
        int startY = cy - height / 2;
        int endY = startY + height - 1;

        // Iterate through bounding box
        for (int x = -size; x <= size; x++) {
            int px = cx + x;
            double xSq = x * x;
            for (int z = -size; z <= size; z++) {
                double distSq = xSq + z * z;

                // Check if within cylinder radius
                if (distSq <= radiusSq) {
                    int pz = cz + z;
                    // For hollow, skip inner cylinder (but not top/bottom caps)
                    boolean isInner = hollow && distSq < innerRadiusSq;

                    if (isInner) {
                        BlockPos3i cap1 = BlockPos3i.of(px, startY, pz);
                        if (context.isWithinBounds(cap1)) {
                            context.setBlock(cap1);
                        }
                        if (endY != startY) {
                            BlockPos3i cap2 = BlockPos3i.of(px, endY, pz);
                            if (context.isWithinBounds(cap2)) {
                                context.setBlock(cap2);
                            }
                        }
                    } else {
                        for (int y = startY; y <= endY; y++) {
                            BlockPos3i pos = BlockPos3i.of(px, y, pz);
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
            // Approximate: perimeter * height + 2 * caps
            int perimeter = (int) (2 * Math.PI * size);
            int capArea = (int) (Math.PI * size * size);
            return perimeter * height + 2 * capArea;
        } else {
            // Volume: pi * r^2 * h
            return (int) (Math.PI * size * size * height);
        }
    }

    public int getHeight() {
        return height;
    }

    public void setHeight(int height) {
        this.height = Math.max(1, height);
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
        return new CylinderBrush(size, height, material, hollow);
    }

    @Override
    public String toString() {
        return String.format("CylinderBrush[r=%d, h=%d, hollow=%s, material=%s]",
            size, height, hollow, material);
    }
}

