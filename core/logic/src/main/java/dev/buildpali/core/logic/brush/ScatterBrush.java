package dev.buildpali.core.logic.brush;

import dev.buildpali.core.logic.edit.terrain.TerrainArea;
import dev.buildpali.core.logic.edit.terrain.TerrainScatter;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.concurrent.ThreadLocalRandom;
import dev.buildpali.api.math.MathUtil;


/**
 * Places a block at random within the radius: on the ground (flowers, pebbles) or over every cell (weathering a wall),
 * thinning out over the last {@code edge} blocks.
 */
public class ScatterBrush extends AbstractBrush implements BrushTool {

    private Block material;
    private double density; // 0.0 – 1.0; the chance of each place
    private final TerrainScatter.Cells cells;
    private final int edge;
    private String mask;

    public ScatterBrush(int radius, Block material, double density) { this(radius, material, density, TerrainScatter.Cells.GROUND, 0); }

    public ScatterBrush(int radius, Block material, double density, TerrainScatter.Cells cells, int edge) {
        this.size     = Math.max(1, radius);
        this.material = material;
        this.density  = MathUtil.clamp(density, 0.01, 1.0);
        this.cells    = cells;
        this.edge     = edge;
    }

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
        TerrainArea area = cells == TerrainScatter.Cells.ALL
            ? TerrainArea.sphere(c.getX(), c.getY(), c.getZ(), size, 0)
            // each column's top searched size above to size + 1 below the click
            : TerrainArea.circle(c.getX(), c.getZ(), size, c.getY() + size, c.getY() - size - 1);
        TerrainScatter.apply(area.fading(edge), cells(ctx), paint(ctx, material), cells, density, rnd());
    }


    @Override public int getEstimatedBlockCount() {
        double places = cells == TerrainScatter.Cells.ALL ? 4.0 / 3.0 * Math.PI * size * size * size : Math.PI * size * size;
        return (int) (places * density);
    }
    @Override public BrushTool copy() { return new ScatterBrush(size, material, density, cells, edge); }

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

