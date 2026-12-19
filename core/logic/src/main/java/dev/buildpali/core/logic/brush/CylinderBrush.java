package dev.buildpali.core.logic.brush;

import dev.buildpali.core.logic.shape.CylinderShape;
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

        // Centre the height on the target block; the shape (and its hollow shell with caps) is CylinderShape's.
        BlockPos3i base = BlockPos3i.of(cx, cy - height / 2, cz);
        new CylinderShape(Math.max(size, 0), height, hollow, base).generatePositions().forEach(pos -> {
            if (context.isWithinBounds(pos)) {
                context.setBlock(pos);
            }
        });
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

