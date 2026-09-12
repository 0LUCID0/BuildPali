package dev.buildpali.core.logic.brush;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Random;

/**
 * FastAsyncWorldEdit's shatter brush: the ground in the sphere breaks into {@code pieces}
 * fragments, with the pattern (air by default) along the cracks between them. The fragments
 * are the cells around random centres in the sphere; a solid block lies on a crack when its
 * two nearest centres are about equally near — within half a block of the plane between them.
 */
public class ShatterBrush extends AbstractBrush implements BrushTool {

    private final Pattern pattern;
    private final int pieces;
    private final Random random;

    public ShatterBrush(int radius, Pattern pattern, int pieces) {
        this(radius, pattern, pieces, new Random());
    }

    ShatterBrush(int radius, Pattern pattern, int pieces, Random random) {
        this.size = Math.max(1, radius);
        this.pattern = pattern;
        this.pieces = Math.max(2, Math.min(64, pieces));
        this.random = random;
    }

    @Override
    public String getBrushId() {
        return "shatter";
    }

    @Override
    public String getDisplayName() {
        return "Shatter Brush (" + pieces + " pieces)";
    }

    @Override
    public void apply(BrushContext context) {
        if (pattern == null) return;
        BlockPos3i c = context.getTargetPos();
        double[][] seeds = new double[pieces][];
        for (int i = 0; i < pieces; i++) {
            // a random point in the sphere
            double x, y, z;
            do {
                x = random.nextDouble() * 2 - 1;
                y = random.nextDouble() * 2 - 1;
                z = random.nextDouble() * 2 - 1;
            } while (x * x + y * y + z * z > 1);
            seeds[i] = new double[]{c.getX() + 0.5 + x * size, c.getY() + 0.5 + y * size, c.getZ() + 0.5 + z * size};
        }
        for (int dx = -size; dx <= size; dx++) {
            for (int dy = -size; dy <= size; dy++) {
                for (int dz = -size; dz <= size; dz++) {
                    if (dx * dx + dy * dy + dz * dz > size * size) continue;
                    BlockPos3i p = c.add(dx, dy, dz);
                    if (!context.isWithinBounds(p)) continue;
                    Block cur = context.getBlock(p);
                    if (!BlendBrush.solid(cur) || !onCrack(seeds, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5)) continue;
                    Block chosen = pattern.apply(null, p, cur);
                    if (chosen != null) context.setBlock(p, chosen);
                }
            }
        }
    }

    /**
     * Whether the point is within half a block of the boundary between its two nearest
     * centres: (d2² − d1²) / 2|c2 − c1| is its distance to the plane halfway between them.
     */
    static boolean onCrack(double[][] seeds, double px, double py, double pz) {
        double s1 = Double.MAX_VALUE, s2 = Double.MAX_VALUE;
        int i1 = -1, i2 = -1;
        for (int i = 0; i < seeds.length; i++) {
            double[] s = seeds[i];
            double d = (px - s[0]) * (px - s[0]) + (py - s[1]) * (py - s[1]) + (pz - s[2]) * (pz - s[2]);
            if (d < s1) {
                s2 = s1; i2 = i1; s1 = d; i1 = i;
            } else if (d < s2) {
                s2 = d; i2 = i;
            }
        }
        if (i2 < 0) return false;
        double[] a = seeds[i1], b = seeds[i2];
        double sep = Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
        return sep > 0 && (s2 - s1) / (2 * sep) < 0.5;
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (4 * Math.PI * size * size);
    }

    @Override
    public Block getMaterial() {
        return null;
    }

    @Override
    public void setMaterial(Block block) {
        // the pattern decides
    }

    @Override
    public BrushTool copy() {
        ShatterBrush b = new ShatterBrush(size, pattern, pieces);
        b.setMask(getMask());
        return b;
    }
}
