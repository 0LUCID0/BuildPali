package dev.buildpali.core.logic.brush;

import dev.buildpali.core.logic.edit.terrain.TerrainArea;
import dev.buildpali.core.logic.edit.terrain.TerrainSplatter;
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
        BlockPos3i c = context.getTargetPos();
        // the sphere weakening to nothing at its rim
        TerrainArea area = TerrainArea.sphere(c.getX(), c.getY(), c.getZ(), size, 1.0);
        int changed = TerrainSplatter.apply(area, cells(context), paint(context, material), intensity, rnd());
        context.sendKey("msg.brush.splatter.done", "count", changed);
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

    /** A fixed random source for tests; null uses the thread's own. */
    private java.util.Random random;

    /** Uses {@code random} for the brush's chances (tests pin a stroke with a seed). */
    SplatterBrush withRandom(java.util.Random random) {
        this.random = random;
        return this;
    }

    private java.util.Random rnd() {
        return random != null ? random : ThreadLocalRandom.current();
    }

}

