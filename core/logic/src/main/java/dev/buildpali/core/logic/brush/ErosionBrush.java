package dev.buildpali.core.logic.brush;

import dev.buildpali.core.logic.edit.terrain.TerrainArea;
import dev.buildpali.core.logic.edit.terrain.TerrainErosion;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.concurrent.ThreadLocalRandom;
import dev.buildpali.api.math.MathUtil;


/**
 * Erosion brush - simulates terrain erosion by lowering terrain and removing loose blocks.
 * Creates natural-looking valleys and worn surfaces.
 */
public class ErosionBrush extends AbstractBrush implements BrushTool {

    private int iterations;
    private Block material; // Not used directly, erosion works on existing terrain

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


    @Override
    public void apply(BrushContext context) {
        BlockPos3i c = context.getTargetPos();
        // the circle weakening to half at its rim, each column's top searched 5 above to 5 below the click
        TerrainArea area = TerrainArea.circle(c.getX(), c.getZ(), size, 0.5, c.getY() + 5, c.getY() - 5);
        int changed = TerrainErosion.apply(area, cells(context), iterations, rnd());
        context.sendKey("msg.brush.erosion.done", "count", changed);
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

    /** A fixed random source for tests; null uses the thread's own. */
    private java.util.Random random;

    /** Uses {@code random} for the brush's chances (tests pin a stroke with a seed). */
    ErosionBrush withRandom(java.util.Random random) {
        this.random = random;
        return this;
    }

    private java.util.Random rnd() {
        return random != null ? random : ThreadLocalRandom.current();
    }

}

