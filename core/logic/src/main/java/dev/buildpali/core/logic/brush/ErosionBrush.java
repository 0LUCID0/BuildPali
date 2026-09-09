package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Random;
import dev.buildpali.api.math.MathUtil;


/**
 * Erosion brush - simulates terrain erosion by lowering terrain and removing loose blocks.
 * Creates natural-looking valleys and worn surfaces.
 */
public class ErosionBrush extends AbstractBrush implements BrushTool {

    private int iterations;
    private Block material; // Not used directly, erosion works on existing terrain
    private final Random random = new Random();

    public ErosionBrush(int radius) {
        this.size = Math.max(1, radius);
        this.iterations = 1;
    }

    public ErosionBrush(int radius, int iterations) {
        this.size = Math.max(1, radius);
        this.iterations = MathUtil.clamp(iterations, 1, 5);
    }

    @Override
    public String getBrushId() {
        return "erosion";
    }

    @Override
    public String getDisplayName() {
        return "Erosion Brush";
    }

    private static final int[] NX = {1, -1, 0, 0, 0, 0};
    private static final int[] NY = {0, 0, 1, -1, 0, 0};
    private static final int[] NZ = {0, 0, 0, 0, 1, -1};

    @Override
    public void apply(BrushContext context) {
        BlockPos3i center = context.getTargetPos();
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        int changed = 0;
        double radiusSq = size * size;
        double invSizeHalf = 0.5 / size;

        for (int iter = 0; iter < iterations; iter++) {
            for (int dx = -size; dx <= size; dx++) {
                int worldX = cx + dx;
                double dxSq = dx * dx;
                for (int dz = -size; dz <= size; dz++) {
                    double distSq = dxSq + dz * dz;
                    // Circular check
                    if (distSq > radiusSq) continue;

                    int worldZ = cz + dz;

                    // Distance from center factor (calculated once per column)
                    double dist = Math.sqrt(distSq);
                    double distFactor = 1.0 - (dist * invSizeHalf);

                    // Find the top block at this column
                    for (int dy = 5; dy >= -5; dy--) {
                        BlockPos3i pos = BlockPos3i.of(worldX, cy + dy, worldZ);
                        if (!context.isWithinBounds(pos)) continue;

                        Block block = context.getBlock(pos);
                        if (block != null && !block.getId().contains("air")) {
                            // Check neighbors - erode if exposed
                            int exposedFaces = countExposedFaces(context, worldX, cy + dy, worldZ);

                            // More exposed = more likely to erode
                            double erodeChance = exposedFaces * 0.15 * distFactor;

                            if (random.nextDouble() < erodeChance) {
                                context.setBlock(pos, null); // Set to air
                                changed++;
                            }
                            break; // Only process top block
                        }
                    }
                }
            }
        }

        context.sendMessage("Erosion applied: " + changed + " blocks removed");
    }

    private static int countExposedFaces(BrushContext context, int x, int y, int z) {
        int exposed = 0;
        for (int i = 0; i < 6; i++) {
            BlockPos3i neighbor = BlockPos3i.of(x + NX[i], y + NY[i], z + NZ[i]);
            Block block = context.getBlock(neighbor);
            if (block == null || block.getId().contains("air")) {
                exposed++;
            }
        }
        return exposed;
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (Math.PI * size * size * iterations * 0.3);
    }

    @Override
    public Block getMaterial() {
        return material;
    }

    @Override
    public void setMaterial(Block block) {
        this.material = block;
    }

    public int getIterations() {
        return iterations;
    }

    public void setIterations(int iterations) {
        this.iterations = MathUtil.clamp(iterations, 1, 5);
    }

    @Override
    public BrushTool copy() {
        return new ErosionBrush(size, iterations);
    }
}

