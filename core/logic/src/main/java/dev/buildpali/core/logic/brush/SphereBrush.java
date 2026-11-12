package dev.buildpali.core.logic.brush;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.SingleBlockPattern;

/**
 * Sphere brush - fills blocks within a spherical radius or places a single block when radius is 0.
 *
 * <p>Supports both single-material placement and multi-block {@link Pattern} expressions,
 * in solid and hollow modes.</p>
 *
 * @author BuildPali
 */
public class SphereBrush extends AbstractBrush implements BrushTool {

    private Pattern pattern;
    private Block material;
    private boolean hollow;

    /**
     * Creates a new sphere brush with a single block material.
     *
     * @param radius the sphere radius (0 for single block, >= 1 for sphere)
     * @param material the block to place
     * @param hollow whether to create a hollow sphere
     */
    public SphereBrush(int radius, Block material, boolean hollow) {
        this.size = Math.max(0, radius);
        this.material = material;
        this.pattern = material != null ? new SingleBlockPattern(material) : null;
        this.hollow = hollow;
    }

    /**
     * Creates a solid sphere brush with a single block material.
     */
    public SphereBrush(int radius, Block material) {
        this(radius, material, false);
    }

    /**
     * Creates a sphere brush whose block is chosen by a {@link Pattern}.
     *
     * @param radius the sphere radius (0 for single block, >= 1 for sphere)
     * @param pattern the pattern to evaluate per block position
     * @param hollow whether to create a hollow sphere
     */
    public SphereBrush(int radius, Pattern pattern, boolean hollow) {
        this.size = Math.max(0, radius);
        this.pattern = pattern;
        this.material = null;
        this.hollow = hollow;
    }

    /**
     * Creates a solid sphere brush evaluated by a {@link Pattern}.
     */
    public SphereBrush(int radius, Pattern pattern) {
        this(radius, pattern, false);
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
        if (center == null) return;

        // Single block mode: exact 1-block placement at target pos without loop overhead
        if (size == 0) {
            if (context.isWithinBounds(center)) {
                applyBlockAt(context, center);
            }
            return;
        }

        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        // Standard voxel grid half-block offset: dx² + dy² + dz² <= (radius + 0.5)²
        double radiusBound = size + 0.5;
        double radiusSq = radiusBound * radiusBound;
        double innerRadiusBound = hollow ? Math.max(0, size - 0.5) : -1;
        double innerRadiusSq = hollow ? innerRadiusBound * innerRadiusBound : -1;

        for (int x = -size; x <= size; x++) {
            double x2 = (double) x * x;
            for (int z = -size; z <= size; z++) {
                double xzSq = x2 + (double) z * z;
                if (xzSq > radiusSq) continue;

                for (int y = -size; y <= size; y++) {
                    double distSq = xzSq + (double) y * y;
                    if (distSq > radiusSq) continue;
                    if (hollow && distSq < innerRadiusSq) continue;

                    BlockPos3i pos = BlockPos3i.of(cx + x, cy + y, cz + z);
                    if (context.isWithinBounds(pos)) {
                        applyBlockAt(context, pos);
                    }
                }
            }
        }
    }

    private void applyBlockAt(BrushContext context, BlockPos3i pos) {
        if (pattern != null) {
            Block current = context.getBlock(pos);
            Block chosen = pattern.apply(null, pos, current);
            if (chosen != null) {
                context.setBlock(pos, chosen);
            }
        } else if (material != null) {
            context.setBlock(pos, material);
        } else {
            context.setBlock(pos);
        }
    }

    @Override
    public int getEstimatedBlockCount() {
        if (size == 0) return 1;
        if (hollow) {
            return (int) (4 * Math.PI * size * size);
        } else {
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
        this.pattern = block != null ? new SingleBlockPattern(block) : null;
    }

    public Pattern getPattern() {
        return pattern;
    }

    public void setPattern(Pattern pattern) {
        this.pattern = pattern;
    }

    public boolean isHollow() {
        return hollow;
    }

    public void setHollow(boolean hollow) {
        this.hollow = hollow;
    }

    @Override
    public BrushTool copy() {
        if (pattern != null && material == null) {
            return new SphereBrush(size, pattern, hollow);
        }
        return new SphereBrush(size, material, hollow);
    }

    @Override
    public String toString() {
        return String.format("SphereBrush[r=%d, hollow=%s, material=%s, pattern=%s]",
            size, hollow, material, pattern);
    }
}
