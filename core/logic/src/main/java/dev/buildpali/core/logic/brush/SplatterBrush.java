package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.concurrent.ThreadLocalRandom;
import dev.buildpali.api.math.MathUtil;


/**
 * Splatter brush - randomly places blocks with decreasing probability from center.
 * Creates natural, organic-looking patterns.
 */
public class SplatterBrush extends AbstractBrush implements BrushTool {

    private Block material;
    private double intensity = 0.5; // 0-1, higher = more blocks

    public SplatterBrush(int radius, Block material) {
        this.size = Math.max(1, radius);
        this.material = material;
    }

    public SplatterBrush(int radius, Block material, double intensity) {
        this.size = Math.max(1, radius);
        this.material = material;
        this.intensity = MathUtil.clamp(intensity, 0.1, 1.0);
    }

    @Override
    public String getBrushId() {
        return "splatter";
    }

    @Override
    public String getDisplayName() {
        return "Splatter Brush";
    }

    @Override
    public void apply(BrushContext context) {
        BlockPos3i center = context.getTargetPos();
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        int changed = 0;
        double radiusSq = size * size;
        double invSize = 1.0 / size;

        for (int dx = -size; dx <= size; dx++) {
            int px = cx + dx;
            double dxSq = dx * dx;
            for (int dz = -size; dz <= size; dz++) {
                double xzSq = dxSq + dz * dz;
                if (xzSq > radiusSq) continue;
                int pz = cz + dz;
                int maxDy = (int) Math.sqrt(radiusSq - xzSq);

                for (int dy = -maxDy; dy <= maxDy; dy++) {
                    double distSq = xzSq + dy * dy;

                    BlockPos3i pos = BlockPos3i.of(px, cy + dy, pz);
                    if (!context.isWithinBounds(pos)) continue;

                    // Probability decreases with distance from center
                    double distance = Math.sqrt(distSq);
                    double probability = intensity * (1.0 - (distance * invSize));

                    // Add randomness
                    probability *= (0.5 + ThreadLocalRandom.current().nextDouble());

                    if (ThreadLocalRandom.current().nextDouble() < probability) {
                        context.setBlock(pos, material);
                        changed++;
                    }
                }
            }
        }

        context.sendMessage("Splatter applied: " + changed + " blocks");
    }

    @Override
    public int getEstimatedBlockCount() {
        int fullSphere = (int) (4.0 / 3.0 * Math.PI * size * size * size);
        return (int) (fullSphere * intensity * 0.5); // Rough estimate
    }

    @Override
    public Block getMaterial() {
        return material;
    }

    @Override
    public void setMaterial(Block block) {
        this.material = block;
    }

    public double getIntensity() {
        return intensity;
    }

    public void setIntensity(double intensity) {
        this.intensity = MathUtil.clamp(intensity, 0.1, 1.0);
    }

    @Override
    public BrushTool copy() {
        return new SplatterBrush(size, material, intensity);
    }
}

