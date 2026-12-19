package dev.buildpali.core.logic.brush;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.core.logic.edit.NoiseKind;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Brush that raises and lowers the ground in a disc by a 2D noise field ({@link NoiseKind}: the same kinds and fields
 * as {@code edit noise}).
 */
public class NoiseBrush extends AbstractBrush implements BrushTool {

    private final String type;
    private final double scale;
    private double intensity = 1.0;
    private Block material;
    private String mask;
    private final long seed = System.nanoTime();
    private final java.util.function.DoubleBinaryOperator field;
    private int height;   // 0: half the radius

    /** How many blocks the most a column goes up or down (0: half the radius). */
    public void setHeight(int blocks) { this.height = Math.max(0, blocks); }

    public NoiseBrush(int radius, String type, double scale) {
        this.size  = Math.max(1, radius);
        NoiseKind kind = NoiseKind.of(type);
        this.type  = (kind != null ? kind : NoiseKind.PERLIN).word();
        this.field = (kind != null ? kind : NoiseKind.PERLIN).field(seed);
        this.scale = Math.max(0.01, scale);
    }

    public NoiseBrush(int radius) { this(radius, "perlin", 1.0); }

    @Override public String getBrushId()    { return "noise_" + type; }
    @Override public String getDisplayName(){ return "Noise Brush [" + type + "]"; }
    @Override public Block  getMaterial()   { return material; }
    @Override public void   setMaterial(Block b) { this.material = b; }
    @Override public String getMask()       { return mask; }
    @Override public void   setMask(String m) { this.mask = m; }

    @Override
    public void apply(BrushContext ctx) {
        BlockPos3i center = ctx.getTargetPos();
        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        int amplitude = height > 0 ? height : Math.max(1, (int)(size * 0.5 * intensity));

        long radiusSq = BlockSampling.reachSquared(size);
        double scaleFactor = scale * 0.1;

        for (int x = -size; x <= size; x++) {
            int px = cx + x;
            int xSq = x * x;
            double nx = px * scaleFactor;
            for (int z = -size; z <= size; z++) {
                if (xSq + z * z > radiusSq) continue;
                int pz = cz + z;
                double nz = pz * scaleFactor;
                double raw = field.applyAsDouble(nx, nz);
                // rounded: truncated, a small brush (amplitude 1) only moved where the noise reached exactly +-1, i.e. nowhere
                int delta = (int) Math.round(raw * amplitude);
                if (delta == 0) continue;

                // Find surface
                int topY = cy;
                Block top = null;
                for (int dy = size; dy >= -size; dy--) {
                    Block b = ctx.getBlock(BlockPos3i.of(px, cy + dy, pz));
                    if (b != null && !isAir(b)) { topY = cy + dy; top = b; break; }
                }
                if (top == null) continue;

                if (delta > 0) {
                    Block placeMat = material != null ? material : top;
                    for (int i = 1; i <= delta; i++) {
                        BlockPos3i pos = BlockPos3i.of(px, topY + i, pz);
                        if (ctx.isWithinBounds(pos)) ctx.setBlock(pos, placeMat);
                    }
                } else {
                    for (int i = 0; i < -delta; i++) {
                        BlockPos3i pos = BlockPos3i.of(px, topY - i, pz);
                        if (ctx.isWithinBounds(pos)) ctx.setBlock(pos, null); // null = air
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

    @Override public int getEstimatedBlockCount() { return (int)(Math.PI * size * size); }
    @Override public BrushTool copy() { NoiseBrush c = new NoiseBrush(size, type, scale); c.height = height; return c; }
}

