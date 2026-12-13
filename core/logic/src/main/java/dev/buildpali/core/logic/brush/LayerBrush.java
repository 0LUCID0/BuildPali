package dev.buildpali.core.logic.brush;

import dev.buildpali.core.logic.edit.terrain.TerrainArea;
import dev.buildpali.core.logic.edit.terrain.TerrainLayer;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Layer brush — paints the terrain surface with depth-based block layers.
 * Simulates natural strata: top layer, sub-surface layer(s), base layer.
 *
 * <p>Depth 0 (surface) → top block, depth 1-3 → middle block, depth > 3 → base block.</p>
 */
public class LayerBrush extends AbstractBrush implements BrushTool {

    private Block topBlock;    // surface layer (depth = 0)
    private Block midBlock;    // sub-surface (depth 1-3)
    private Block baseBlock;   // deep (depth > 3)
    private int   topDepth  = 1;
    private int   midDepth  = 3;
    private String mask;

    public LayerBrush(int radius, Block topBlock, Block midBlock, Block baseBlock) {
        this.size      = Math.max(1, radius);
        this.topBlock  = topBlock;
        this.midBlock  = midBlock != null ? midBlock : topBlock;
        this.baseBlock = baseBlock != null ? baseBlock : (midBlock != null ? midBlock : topBlock);
    }

    /** Convenience: grass surface. */
    public LayerBrush(int radius, Block surface) {
        this(radius, surface, surface, surface);
    }

    @Override public String getBrushId()    { return "layer"; }
    @Override public String getDisplayName(){ return "Layer Brush"; }
    @Override public Block  getMaterial()   { return topBlock; }
    @Override public void   setMaterial(Block b) { this.topBlock = b; }
    @Override public String getMask()       { return mask; }
    @Override public void   setMask(String m) { this.mask = m; }

    @Override
    public void apply(BrushContext ctx) {
        BlockPos3i c = ctx.getTargetPos();
        // each column's top searched size above to size below the click (the click's height when none is found)
        TerrainArea area = TerrainArea.circle(c.getX(), c.getZ(), size, c.getY() + size, c.getY() - size);
        TerrainLayer.apply(area, cells(ctx), paint(ctx, topBlock), paint(ctx, midBlock), paint(ctx, baseBlock),
            midDepth, size + midDepth + 2, c.getY());
    }


    @Override public int getEstimatedBlockCount() { return (int)(Math.PI * size * size * (topDepth + midDepth + 2)); }
    @Override public BrushTool copy() { return new LayerBrush(size, topBlock, midBlock, baseBlock); }
}

