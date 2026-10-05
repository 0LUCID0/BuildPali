package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.Locale;

/**
 * Procedural noise brush that deforms terrain using various noise algorithms.
 *
 * <p>Algorithms:
 * <ul>
 *   <li>"perlin" — smooth gradient-based terrain modulation</li>
 *   <li>"ridged" — sharp ridge features (mountains, canyons)</li>
 *   <li>"billow" — puffed/cloud-like rolling hills</li>
 *   <li>"cellular"/"voronoi" — Worley cellular pattern</li>
 * </ul>
 */
public class NoiseBrush extends AbstractBrush implements BrushTool {

    private final String type;
    private final double scale;
    private double intensity = 1.0;
    private Block material;
    private String mask;
    private final long seed = System.nanoTime();
    private int height;   // 0: half the radius

    /** How many blocks the most a column goes up or down (0: half the radius). */
    public void setHeight(int blocks) { this.height = Math.max(0, blocks); }

    public NoiseBrush(int radius, String type, double scale) {
        this.size  = Math.max(1, radius);
        this.type  = type != null ? type.toLowerCase(Locale.ROOT) : "perlin";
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

        int radiusSq = size * size;
        double scaleFactor = scale * 0.1;

        for (int x = -size; x <= size; x++) {
            int px = cx + x;
            int xSq = x * x;
            double nx = px * scaleFactor;
            for (int z = -size; z <= size; z++) {
                if (xSq + z * z > radiusSq) continue;
                int pz = cz + z;
                double nz = pz * scaleFactor;
                double raw = sampleNoise(nx, nz);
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

    private double sampleNoise(double x, double z) {
        switch (type) {
            case "ridged":  return 1.0 - 2.0 * Math.abs(valueNoise2D(x, z));
            case "billow":  return 2.0 * Math.abs(valueNoise2D(x, z)) - 1.0;
            case "cellular": case "voronoi": return voronoiNoise(x, z);
            default: return valueNoise2D(x, z);
        }
    }

    private double valueNoise2D(double x, double z) {
        int xi = (int)Math.floor(x), zi = (int)Math.floor(z);
        double xf = x - xi, zf = z - zi;
        double u = fade(xf), v = fade(zf);
        return lerp(v, lerp(u, hash2D(xi, zi), hash2D(xi+1, zi)),
                       lerp(u, hash2D(xi, zi+1), hash2D(xi+1, zi+1)));
    }
    private double voronoiNoise(double x, double z) {
        int xi = (int)Math.floor(x), zi = (int)Math.floor(z);
        double minD = Double.MAX_VALUE;
        for (int cx = xi-1; cx <= xi+1; cx++)
            for (int cz = zi-1; cz <= zi+1; cz++) {
                double px = cx + hash2D(cx, cz)*0.5+0.5;
                double pz = cz + hash2D(cx, cz+9973)*0.5+0.5;
                double d = (x-px)*(x-px)+(z-pz)*(z-pz);
                if (d < minD) minD = d;
            }
        return Math.min(1, Math.sqrt(minD))*2 - 1;
    }
    private double hash2D(int x, int z) {
        long n = seed ^ (x * 374761393L) ^ (z * 668265263L);
        n = (n ^ (n >> 13)) * 1274126177L;
        return (double)((n ^ (n >> 16)) & 0xFFFFFFL) / 0x800000L - 1.0;
    }
    private static double fade(double t) { return t*t*t*(t*(t*6-15)+10); }
    private static double lerp(double t, double a, double b) { return a + t*(b-a); }

    @Override public int getEstimatedBlockCount() { return (int)(Math.PI * size * size); }
    @Override public BrushTool copy() { NoiseBrush c = new NoiseBrush(size, type, scale); c.height = height; return c; }
}

