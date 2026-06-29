package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Fill brush — fills depressions/holes below the surface within the radius.
 * Works column by column: scans downward from the surface to fill air pockets
 * up to {@code depth} blocks deep.
 */
public class FillBrush extends AbstractBrush implements BrushTool {

    private Block material;
    private int   depth;
    private String mask;

    public FillBrush(int radius, Block material, int depth) {
        this.size     = Math.max(1, radius);
        this.material = material;
        this.depth    = Math.max(1, depth);
    }

    public FillBrush(int radius, Block material) { this(radius, material, 3); }

    @Override public String getBrushId()    { return "fill"; }
    @Override public String getDisplayName(){ return "Fill Brush"; }
    @Override public Block  getMaterial()   { return material; }
    @Override public void   setMaterial(Block b) { this.material = b; }
    @Override public String getMask()       { return mask; }
    @Override public void   setMask(String m) { this.mask = m; }

    @Override
    public void apply(BrushContext ctx) {
        if (material == null) return;
        BlockPos3i center = ctx.getTargetPos();
        int cx = center.getX(), cy = center.getY(), cz = center.getZ();

        for (int x = -size; x <= size; x++) {
            for (int z = -size; z <= size; z++) {
                if (x*x + z*z > size*size) continue;
                // Fill air blocks from surface down to `depth`
                for (int dy = 0; dy >= -depth; dy--) {
                    BlockPos3i pos = BlockPos3i.of(cx+x, cy+dy, cz+z);
                    if (!ctx.isWithinBounds(pos)) continue;
                    Block cur = ctx.getBlock(pos);
                    if (cur == null || isAir(cur)) ctx.setBlock(pos, material);
                }
            }
        }
    }

    private static boolean isAir(Block b) {
        if (b == null) return true;
        String id = b.getId();
        return id == null || id.contains("air");
    }

    @Override public int getEstimatedBlockCount() { return (int)(Math.PI * size * size * depth / 2); }
    @Override public BrushTool copy() { return new FillBrush(size, material, depth); }
}

