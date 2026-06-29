package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Extinguish brush — removes fire blocks ({@code minecraft:fire}, {@code minecraft:soul_fire})
 * within the given radius.
 */
public class ExtinguishBrush extends AbstractBrush implements BrushTool {

    private Block material; // unused; extinguish replaces fire with air
    private String mask;

    public ExtinguishBrush(int radius) { this.size = Math.max(1, radius); }

    @Override public String getBrushId()    { return "extinguish"; }
    @Override public String getDisplayName(){ return "Extinguish Brush"; }
    @Override public Block  getMaterial()   { return material; }
    @Override public void   setMaterial(Block b) { this.material = b; }
    @Override public String getMask()       { return mask; }
    @Override public void   setMask(String m) { this.mask = m; }

    @Override
    public void apply(BrushContext ctx) {
        BlockPos3i center = ctx.getTargetPos();
        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        for (int x = -size; x <= size; x++)
            for (int y = -size; y <= size; y++)
                for (int z = -size; z <= size; z++) {
                    if (x*x + y*y + z*z > size*size) continue;
                    BlockPos3i pos = BlockPos3i.of(cx+x, cy+y, cz+z);
                    if (!ctx.isWithinBounds(pos)) continue;
                    Block b = ctx.getBlock(pos);
                    if (isFire(b)) ctx.setBlock(pos, null); // null = air
                }
    }

    private static boolean isFire(Block b) {
        if (b == null) return false;
        String id = b.getId();
        return id != null && (id.contains("fire") || id.contains("campfire"));
    }

    @Override public int getEstimatedBlockCount() { return (int)((4.0/3.0)*Math.PI*size*size*size / 10); }
    @Override public BrushTool copy() { return new ExtinguishBrush(size); }
}

