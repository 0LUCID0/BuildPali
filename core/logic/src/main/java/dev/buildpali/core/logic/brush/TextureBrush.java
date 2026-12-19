package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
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

    private static final int[] LATERAL_DX = {1, -1, 0, 0};
    private static final int[] LATERAL_DZ = {0, 0, 1, -1};

    @Override
    public void apply(BrushContext ctx) {
        BlockPos3i center = ctx.getTargetPos();
        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        long radiusSq = BlockSampling.reachSquared(size);

        for (int x = -size; x <= size; x++) {
            int px = cx + x;
            int xSq = x * x;
            for (int z = -size; z <= size; z++) {
                int xzSq = xSq + z * z;
                if (xzSq > radiusSq) continue;
                int pz = cz + z;
                int maxY = (int) Math.sqrt(radiusSq - xzSq);

                for (int y = -maxY; y <= maxY; y++) {
                    int py = cy + y;
                    BlockPos3i pos = BlockPos3i.of(px, py, pz);
                    if (!ctx.isWithinBounds(pos)) continue;
                    Block cur = ctx.getBlock(pos);
                    if (cur == null || isAir(cur)) continue;
                    // Estimate slope by counting solid neighbors above
                    double slope = computeSlope(ctx, px, py, pz);
                    Block place = slope <= slopeCutoff ? flatBlock : steepBlock;
                    if (place != null) ctx.setBlock(pos, place);
                }
            }
        }
    }

    /** Slope 0.0 = flat top (no solid above), 1.0 = fully vertical (solid on all sides). */
    private static double computeSlope(BrushContext ctx, int x, int y, int z) {
        Block above = ctx.getBlock(BlockPos3i.of(x, y+1, z));
        if (above != null && !isAir(above)) return 1.0; // covered → steep
        // Count solid lateral neighbors
        int solid = 0;
        for (int i = 0; i < 4; i++) {
            Block n = ctx.getBlock(BlockPos3i.of(x + LATERAL_DX[i], y, z + LATERAL_DZ[i]));
            if (n != null && !isAir(n)) solid++;
        }
        return solid * 0.25;
    }

    private static boolean isAir(Block b) {
        if (b == null) return true;
        String id = b.getId();
        return id == null || Block.isAirId(id);
    }

    @Override public int getEstimatedBlockCount() { return (int)((4.0/3.0) * Math.PI * size*size*size); }
    @Override public BrushTool copy() { return new TextureBrush(size, flatBlock, steepBlock, slopeCutoff); }
}

