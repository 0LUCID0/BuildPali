package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.math.MathUtil;


/**
 * Texture brush — places different blocks based on the surface slope angle.
 * Flat surfaces get one block, steep/vertical surfaces get another.
 *
 * <ul>
 *   <li>slope ≤ slopeCutoff → flatBlock</li>
 *   <li>slope > slopeCutoff → steepBlock</li>
 * </ul>
 * Useful for natural-looking cliff texturing (e.g., grass on flat, stone on steep).
 */
public class TextureBrush extends AbstractBrush implements BrushTool {

    private Block flatBlock;   // used on flat / gentle slopes
    private Block steepBlock;  // used on steep slopes / cliffs
    private double slopeCutoff = 0.5; // 0 = all steep, 1 = all flat
    private String mask;

    public TextureBrush(int radius, Block flatBlock, Block steepBlock, double slopeCutoff) {
        this.size        = Math.max(1, radius);
        this.flatBlock   = flatBlock;
        this.steepBlock  = steepBlock != null ? steepBlock : flatBlock;
        this.slopeCutoff = MathUtil.clamp(slopeCutoff, 0.0, 1.0);
    }

    public TextureBrush(int radius, Block flat, Block steep) { this(radius, flat, steep, 0.5); }

    @Override public String getBrushId()    { return "texture"; }
    @Override public String getDisplayName(){ return "Texture Brush"; }
    @Override public Block  getMaterial()   { return flatBlock; }
    @Override public void   setMaterial(Block b) { this.flatBlock = b; }
    @Override public String getMask()       { return mask; }
    @Override public void   setMask(String m) { this.mask = m; }

    @Override
    public void apply(BrushContext ctx) {
        BlockPos3i center = ctx.getTargetPos();
        int cx = center.getX(), cy = center.getY(), cz = center.getZ();

        for (int x = -size; x <= size; x++) {
            for (int y = -size; y <= size; y++) {
                for (int z = -size; z <= size; z++) {
                    if (x*x + y*y + z*z > size*size) continue;
                    BlockPos3i pos = BlockPos3i.of(cx+x, cy+y, cz+z);
                    if (!ctx.isWithinBounds(pos)) continue;
                    Block cur = ctx.getBlock(pos);
                    if (cur == null || isAir(cur)) continue;
                    // Estimate slope by counting solid neighbors above
                    double slope = computeSlope(ctx, cx+x, cy+y, cz+z);
                    Block place = slope <= slopeCutoff ? flatBlock : steepBlock;
                    if (place != null) ctx.setBlock(pos, place);
                }
            }
        }
    }

    /** Slope 0.0 = flat top (no solid above), 1.0 = fully vertical (solid on all sides). */
    private double computeSlope(BrushContext ctx, int x, int y, int z) {
        Block above = ctx.getBlock(BlockPos3i.of(x, y+1, z));
        if (above != null && !isAir(above)) return 1.0; // covered → steep
        // Count solid lateral neighbors
        int solid = 0;
        int[] dx = {1,-1,0,0}, dz = {0,0,1,-1};
        for (int i = 0; i < 4; i++) {
            Block n = ctx.getBlock(BlockPos3i.of(x+dx[i], y, z+dz[i]));
            if (n != null && !isAir(n)) solid++;
        }
        return solid / 4.0;
    }

    private static boolean isAir(Block b) {
        if (b == null) return true;
        String id = b.getId();
        return id == null || id.contains("air");
    }

    @Override public int getEstimatedBlockCount() { return (int)((4.0/3.0) * Math.PI * size*size*size); }
    @Override public BrushTool copy() { return new TextureBrush(size, flatBlock, steepBlock, slopeCutoff); }
}

