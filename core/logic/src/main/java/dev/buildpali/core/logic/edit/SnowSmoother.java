package dev.buildpali.core.logic.edit;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;

import java.util.Collections;

/**
 * WorldEdit's snowsmooth: smooths the surface of the snow and lays it back as snow layers,
 * never touching what is under the snow. The surface is a height map in eighths of a block —
 * a snow layer counts its {@code layers}, any other block its full top — smoothed with
 * WorldEdit's 5×5 Gaussian kernel (σ = 1). Where the smoothed surface is above the ground,
 * snow makes up the difference (full layers stacked, the rest on top); where it is at the
 * ground, the snow goes. Snow is only added onto ground that can hold it.
 */
public final class SnowSmoother {

    public static final String SNOW = "minecraft:snow";

    /** Reads the block at a position (null = air). */
    public interface Reader {
        Block get(int x, int y, int z);
    }

    /** Receives a changed cell: a snow layer, or null for air. */
    public interface Writer {
        void set(BlockPos3i pos, Block block);
    }

    /** Which columns are in (the selection's shape, the brush's disc). */
    public interface Footprint {
        boolean contains(int x, int z);
    }

    /** Whether snow can lie on top of a block (the platform knows full top faces). */
    public interface GroundTest {
        boolean holdsSnow(Block block);
    }

    private static final double[] KERNEL = gaussian(5, 1.0);

    private SnowSmoother() {}

    /**
     * Smooths the snow over the columns of the box {@code min..max} in {@code footprint}.
     *
     * @param maxStack full snow blocks allowed under the top layer (WorldEdit's -l, default 1):
     *                 without a cap the foot of a cliff would fill with the cliff's height
     * @return the number of cells changed
     */
    public static int smooth(Reader world, BlockPos3i min, BlockPos3i max, Footprint footprint,
                             GroundTest ground, int iterations, int maxStack, Writer out) {
        int w = max.getX() - min.getX() + 1, d = max.getZ() - min.getZ() + 1;
        int minY = min.getY(), maxY = max.getY();
        // per column: ground top and snow top, both in eighths of a block (negative below y 0);
        // valid: the column has a surface in reach (the others are left alone)
        int[] groundTop = new int[w * d], snowTop = new int[w * d];
        boolean[] valid = new boolean[w * d], holds = new boolean[w * d];
        for (int i = 0; i < w; i++) {
            for (int k = 0; k < d; k++) {
                int c = i * d + k;
                int x = min.getX() + i, z = min.getZ() + k;
                if (!footprint.contains(x, z)) continue;
                int y = maxY;
                while (y >= minY && isAir(world.get(x, y, z))) y--;
                if (y < minY) continue;
                valid[c] = true;
                Block top = world.get(x, y, z);
                if (isSnow(top)) {
                    int layersTop = y * 8 + layers(top);
                    int bottom = y;
                    while (bottom - 1 >= minY && isSnow(world.get(x, bottom - 1, z))) bottom--;
                    groundTop[c] = bottom * 8;
                    snowTop[c] = layersTop;
                    holds[c] = true;   // snow already lies here
                } else {
                    groundTop[c] = (y + 1) * 8;
                    snowTop[c] = groundTop[c];
                    holds[c] = ground.holdsSnow(top);
                }
            }
        }

        double[] h = new double[w * d];
        for (int c = 0; c < h.length; c++) h[c] = snowTop[c];
        for (int it = 0; it < Math.max(1, iterations); it++) h = blur(h, valid, w, d);

        int changed = 0;
        int ceiling = (maxY + 1) * 8;
        for (int i = 0; i < w; i++) {
            for (int k = 0; k < d; k++) {
                int c = i * d + k;
                if (!valid[c]) continue;
                int target = (int) Math.round(h[c]);
                if (!holds[c]) target = groundTop[c];
                // the cap never lowers snow that was already deeper
                target = Math.min(target, Math.max(snowTop[c], groundTop[c] + 8 * (Math.max(0, maxStack) + 1)));
                target = Math.max(groundTop[c], Math.min(ceiling, target));
                if (target == snowTop[c]) continue;
                int x = min.getX() + i, z = min.getZ() + k;
                int base = groundTop[c] / 8;
                int oldCells = (snowTop[c] - groundTop[c] + 7) / 8;
                int newCells = (target - groundTop[c] + 7) / 8;
                for (int n = 0; n < Math.max(oldCells, newCells); n++) {
                    int y = base + n;
                    int oldLayers = Math.max(0, Math.min(8, snowTop[c] - groundTop[c] - n * 8));
                    int newLayers = Math.max(0, Math.min(8, target - groundTop[c] - n * 8));
                    if (oldLayers == newLayers) continue;
                    out.set(BlockPos3i.of(x, y, z), newLayers == 0 ? null : snow(newLayers));
                    changed++;
                }
            }
        }
        return changed;
    }

    /** One Gaussian pass over the columns that have a surface; the others don't weigh in. */
    private static double[] blur(double[] h, boolean[] valid, int w, int d) {
        double[] out = new double[h.length];
        int r = 2;
        for (int i = 0; i < w; i++) {
            for (int k = 0; k < d; k++) {
                int c = i * d + k;
                if (!valid[c]) continue;
                double sum = 0, weight = 0;
                for (int di = -r; di <= r; di++) {
                    for (int dk = -r; dk <= r; dk++) {
                        int ni = i + di, nk = k + dk;
                        if (ni < 0 || nk < 0 || ni >= w || nk >= d) continue;
                        int n = ni * d + nk;
                        if (!valid[n]) continue;
                        double kw = KERNEL[(di + r) * 5 + (dk + r)];
                        sum += h[n] * kw;
                        weight += kw;
                    }
                }
                out[c] = weight > 0 ? sum / weight : h[c];
            }
        }
        return out;
    }

    private static double[] gaussian(int size, double sigma) {
        double[] k = new double[size * size];
        int r = size / 2;
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                double dx = i - r, dz = j - r;
                k[i * size + j] = Math.exp(-(dx * dx + dz * dz) / (2 * sigma * sigma));
            }
        }
        return k;
    }

    public static Block snow(int layers) {
        return new SimpleBlock(SNOW, Collections.singletonMap("layers", String.valueOf(Math.max(1, Math.min(8, layers)))));
    }

    static boolean isSnow(Block b) {
        return b != null && SNOW.equals(b.getId());
    }

    static int layers(Block snow) {
        String v = snow.getProperties() == null ? null : snow.getProperties().get("layers");
        try {
            return v == null ? 1 : Math.max(1, Math.min(8, Integer.parseInt(v)));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    static boolean isAir(Block b) {
        if (b == null) return true;
        String id = b.getId();
        return id == null || id.endsWith(":air") || id.endsWith(":cave_air") || id.endsWith(":void_air") || "air".equals(id);
    }
}
