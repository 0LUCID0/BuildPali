package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Random;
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
    private final Random random = new Random();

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
        BlockPos3i center = ctx.getTargetPos();
        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        int radiusSq = size * size;

        for (int x = -size; x <= size; x++) {
            int px = cx + x;
            int xSq = x * x;
            for (int z = -size; z <= size; z++) {
                if (xSq + z * z > radiusSq) continue;
                if (random.nextDouble() > density) continue;
                int pz = cz + z;
                // Find top of surface in this column
                for (int dy = size; dy >= -size - 1; dy--) {
                    BlockPos3i pos = BlockPos3i.of(px, cy + dy, pz);
                    Block cur = ctx.getBlock(pos);
                    if (cur != null && !isAir(cur)) {
                        // Place material one block above this
                        BlockPos3i above = BlockPos3i.of(px, cy + dy + 1, pz);
                        if (ctx.isWithinBounds(above)) {
                            Block aboveBlock = ctx.getBlock(above);
                            if (aboveBlock == null || isAir(aboveBlock)) {
                                ctx.setBlock(above, material);
                            }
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
        return id == null || id.contains("air");
    }

    @Override public int getEstimatedBlockCount() { return (int)(Math.PI * size * size * density); }
    @Override public BrushTool copy() { return new ScatterBrush(size, material, density); }
}

