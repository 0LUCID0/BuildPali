package dev.buildpali.core.logic.brush;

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
        BlockPos3i center = ctx.getTargetPos();
        int cx = center.getX(), cy = center.getY(), cz = center.getZ();

        int radiusSq = size * size;
        int maxDepth = size + midDepth + 2;

        for (int x = -size; x <= size; x++) {
            int px = cx + x;
            int xSq = x * x;
            for (int z = -size; z <= size; z++) {
                if (xSq + z * z > radiusSq) continue;
                int pz = cz + z;
                // Find surface Y in this column
                int topY = cy;
                for (int dy = size; dy >= -size; dy--) {
                    Block b = ctx.getBlock(BlockPos3i.of(px, cy + dy, pz));
                    if (b != null && !isAir(b)) { topY = cy + dy; break; }
                }
                // Apply layers downward from surface
                for (int depth = 0; depth < maxDepth; depth++) {
                    BlockPos3i pos = BlockPos3i.of(px, topY - depth, pz);
                    if (!ctx.isWithinBounds(pos)) continue;
                    Block cur = ctx.getBlock(pos);
                    if (cur == null || isAir(cur)) continue;
                    Block place = depth == 0 ? topBlock : depth <= midDepth ? midBlock : baseBlock;
                    if (place != null) ctx.setBlock(pos, place);
                }
            }
        }
    }

    private static boolean isAir(Block b) {
        if (b == null) return true;
        String id = b.getId();
        return id == null || id.contains("air");
    }

    @Override public int getEstimatedBlockCount() { return (int)(Math.PI * size * size * (topDepth + midDepth + 2)); }
    @Override public BrushTool copy() { return new LayerBrush(size, topBlock, midBlock, baseBlock); }
}

