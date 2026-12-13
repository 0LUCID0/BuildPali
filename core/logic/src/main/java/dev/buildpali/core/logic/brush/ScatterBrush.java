package dev.buildpali.core.logic.brush;

import dev.buildpali.core.logic.edit.terrain.TerrainArea;
import dev.buildpali.core.logic.edit.terrain.TerrainScatter;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.concurrent.ThreadLocalRandom;
import dev.buildpali.api.math.MathUtil;


/**
 * Scatter brush — randomly places a block on exposed surfaces within the radius.
 * Useful for scattering decoration blocks (flowers, ore, gravel patches, etc.).
 */
public class ScatterBrush extends AbstractBrush implements BrushTool {

    private Block material;
    private double density; // 0.0 – 1.0; fraction of surface blocks to place
    private boolean surfaceOnly = true;
    private String mask;

    public ScatterBrush(int radius, Block material, double density) {
        this.size     = Math.max(1, radius);
        this.material = material;
        this.density  = MathUtil.clamp(density, 0.01, 1.0);
    }

    public ScatterBrush(int radius, Block material) { this(radius, material, 0.3); }

    @Override public String getBrushId()    { return "scatter"; }
    @Override public String getDisplayName(){ return "Scatter Brush"; }
    @Override public Block  getMaterial()   { return material; }
    @Override public void   setMaterial(Block b) { this.material = b; }
    @Override public String getMask()       { return mask; }
    @Override public void   setMask(String m) { this.mask = m; }

    @Override
    public void apply(BrushContext ctx) {
        if (material == null) return;
        BlockPos3i c = ctx.getTargetPos();
        // each column's top searched size above to size + 1 below the click
        TerrainArea area = TerrainArea.circle(c.getX(), c.getZ(), size, c.getY() + size, c.getY() - size - 1);
        TerrainScatter.apply(area, cells(ctx), paint(ctx, material), density, rnd());
    }


    @Override public int getEstimatedBlockCount() { return (int)(Math.PI * size * size * density); }
    @Override public BrushTool copy() { return new ScatterBrush(size, material, density); }

    /** A fixed random source for tests; null uses the thread's own. */
    private java.util.Random random;

    /** Uses {@code random} for the brush's chances (tests pin a stroke with a seed). */
    ScatterBrush withRandom(java.util.Random random) {
        this.random = random;
        return this;
    }

    private java.util.Random rnd() {
        return random != null ? random : ThreadLocalRandom.current();
    }

}

