package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Snow brush — places a snow layer ({@code minecraft:snow}) on top of exposed surfaces
 * within the brush radius.
 */
public class SnowBrush extends AbstractBrush implements BrushTool {

    private Block snowBlock; // set by the platform via setMaterial
    private String mask;

    public SnowBrush(int radius) { this.size = Math.max(1, radius); }

    @Override public String getBrushId()    { return "snow"; }
    @Override public String getDisplayName(){ return "Snow Brush"; }
    @Override public Block  getMaterial()   { return snowBlock; }
    @Override public void   setMaterial(Block b) { this.snowBlock = b; }
    @Override public String getMask()       { return mask; }
    @Override public void   setMask(String m) { this.mask = m; }

    @Override
    public void apply(BrushContext ctx) {
        if (snowBlock == null) return;
        BlockPos3i center = ctx.getTargetPos();
        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        long radiusSq = BlockSampling.reachSquared(size);

        for (int x = -size; x <= size; x++) {
            int px = cx + x;
            int xSq = x * x;
            for (int z = -size; z <= size; z++) {
                if (xSq + z * z > radiusSq) continue;
                int pz = cz + z;
                // Find surface
                for (int dy = size; dy >= -size; dy--) {
                    BlockPos3i pos = BlockPos3i.of(px, cy + dy, pz);
                    Block cur = ctx.getBlock(pos);
                    if (cur != null && !isAir(cur) && !isLiquid(cur)) {
                        BlockPos3i above = BlockPos3i.of(px, cy + dy + 1, pz);
                        if (ctx.isWithinBounds(above)) {
                            Block a = ctx.getBlock(above);
                            if (a == null || isAir(a)) ctx.setBlock(above, snowBlock);
                        }
                        break;
                    }
                }
            }
        }
    }

    private static boolean isAir(Block b) {
        if (b == null) return true;
        String id = b.getId();
        return id == null || Block.isAirId(id);
    }

    private static boolean isLiquid(Block b) {
        if (b == null) return false;
        String id = b.getId();
        return id != null && (id.contains("water") || id.contains("lava"));
    }

    @Override public int getEstimatedBlockCount() { return (int)(Math.PI * size * size); }
    @Override public BrushTool copy() { SnowBrush c = new SnowBrush(size); c.snowBlock = snowBlock; return c; }
}

