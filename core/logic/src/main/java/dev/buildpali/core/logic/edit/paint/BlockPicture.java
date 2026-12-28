package dev.buildpali.core.logic.edit.paint;

import dev.buildpali.core.logic.edit.Oklab;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Turns a picture into blocks: scales it to the size asked for and gives each cell a block of the palette, mixing blocks
 * where no single one has the colour. The same picture, size and palette always give the same blocks.
 */
public final class BlockPicture {

    /** How cells whose colour no block has are shared between blocks: the position dithers, or error diffusion. */
    public enum Mixing {
        NONE(Dither.NONE),
        BLUE(Dither.BLUE),
        BAYER(Dither.BAYER),
        /** What a block misses of its pixel's colour is passed on to the cells after it (Floyd-Steinberg). */
        DIFFUSE(null);

        private final Dither dither;

        Mixing(Dither dither) {
            this.dither = dither;
        }

        public String word() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** The mixing written as {@code word} in any case; null when there is none. */
        public static Mixing of(String word) {
            for (Mixing m : values()) if (m.word().equalsIgnoreCase(word.trim())) return m;
            return null;
        }

        public static String[] words() {
            String[] out = new String[values().length];
            for (int i = 0; i < out.length; i++) out[i] = values()[i].word();
            return out;
        }
    }

    /** Blocks tried in pairs for one colour: the nearest ones; farther ones only make the mix coarser. */
    private static final int NEAREST = 16;
    /** What a pair's own contrast costs against missing the colour: a coarse mix shows as speckle. */
    private static final double SPECKLE = 0.05;

    private final String[] ids;
    private final double[][] lab;
    private final double[][] linear;

    private BlockPicture(Map<String, Integer> palette) {
        int n = palette.size();
        ids = new String[n];
        lab = new double[n][];
        linear = new double[n][];
        int i = 0;
        for (Map.Entry<String, Integer> e : palette.entrySet()) {
            ids[i] = e.getKey();
            lab[i] = Oklab.fromRgb(e.getValue());
            linear[i++] = linearOf(e.getValue());
        }
    }

    /**
     * The block id of every cell, {@code [x][y]} with y down as in the picture; null where it is mostly see-through.
     *
     * @param argb    the picture, {@code argb[x][y]}
     * @param palette block id → 0xRRGGBB, at least one
     */
    public static String[][] of(int[][] argb, int width, int height, Mixing mixing, Map<String, Integer> palette) {
        if (palette.isEmpty()) throw new IllegalArgumentException("no block to paint with");
        int[][] cells = scale(argb, width, height);
        BlockPicture p = new BlockPicture(palette);
        return mixing.dither == null ? p.diffused(cells) : p.dithered(cells, mixing.dither);
    }

    /**
     * The picture at another size: each cell is the average, in linear light, of the pixels it covers, or its nearest
     * pixel where the picture is no larger, so pixel art stays sharp.
     */
    static int[][] scale(int[][] argb, int width, int height) {
        int w = argb.length, h = argb[0].length;
        int[][] out = new int[width][height];
        for (int x = 0; x < width; x++) {
            int[] xs = span(x, width, w);
            for (int y = 0; y < height; y++) {
                int[] ys = span(y, height, h);
                out[x][y] = average(argb, xs, ys);
            }
        }
        return out;
    }

    /** The source pixels {from, to) of one cell. */
    private static int[] span(int cell, int cells, int pixels) {
        if (pixels <= cells) {
            int at = Math.min(pixels - 1, (int) ((cell + 0.5) * pixels / cells));
            return new int[]{at, at + 1};
        }
        return new int[]{(int) ((long) cell * pixels / cells), (int) ((long) (cell + 1) * pixels / cells)};
    }

    private static int average(int[][] argb, int[] xs, int[] ys) {
        if (xs[1] - xs[0] == 1 && ys[1] - ys[0] == 1) return argb[xs[0]][ys[0]];
        double r = 0, g = 0, b = 0, alpha = 0;
        for (int x = xs[0]; x < xs[1]; x++) {
            for (int y = ys[0]; y < ys[1]; y++) {
                int p = argb[x][y];
                int a = p >>> 24;
                r += a * Oklab.toLinear(p >> 16 & 0xFF);
                g += a * Oklab.toLinear(p >> 8 & 0xFF);
                b += a * Oklab.toLinear(p & 0xFF);
                alpha += a;
            }
        }
        if (alpha == 0) return 0;
        int a = (int) Math.round(alpha / ((xs[1] - xs[0]) * (ys[1] - ys[0])));
        return a << 24 | Oklab.toSrgb(r / alpha) << 16 | Oklab.toSrgb(g / alpha) << 8 | Oklab.toSrgb(b / alpha);
    }

    private static boolean seeThrough(int argb) {
        return argb >>> 24 < 128;
    }

    private String[][] dithered(int[][] cells, Dither dither) {
        String[][] out = new String[cells.length][cells[0].length];
        Map<Integer, Mix> mixes = new HashMap<Integer, Mix>();
        for (int x = 0; x < cells.length; x++) {
            for (int y = 0; y < cells[0].length; y++) {
                if (seeThrough(cells[x][y])) continue;
                int rgb = cells[x][y] & 0xFFFFFF;
                Mix mix = mixes.get(rgb);
                if (mix == null) {
                    mix = dither == Dither.NONE ? single(nearest(Oklab.fromRgb(rgb))) : mix(rgb);
                    mixes.put(rgb, mix);
                }
                out[x][y] = ids[dither.at(x, y, 0) < mix.lightShare ? mix.light : mix.dark];
            }
        }
        return out;
    }

    /** Two palette blocks and the share of cells the lighter one takes. */
    private static final class Mix {
        final int dark, light;
        final double lightShare;

        Mix(int dark, int light, double lightShare) {
            this.dark = dark;
            this.light = light;
            this.lightShare = lightShare;
        }
    }

    private static Mix single(int block) {
        return new Mix(block, block, 0);
    }

    /** The pair of blocks whose mix, seen from afar, is nearest {@code rgb} without being needlessly coarse. */
    private Mix mix(int rgb) {
        double[] want = Oklab.fromRgb(rgb), wantLinear = linearOf(rgb);
        int[] near = nearestFew(want);
        Mix best = single(near[0]);
        double bestCost = Oklab.distanceSq(want, lab[near[0]]);
        for (int i = 0; i < near.length; i++) {
            for (int j = i + 1; j < near.length; j++) {
                boolean swap = lab[near[i]][0] > lab[near[j]][0];
                int dark = swap ? near[j] : near[i], light = swap ? near[i] : near[j];
                double[] from = linear[dark], to = linear[light];
                double along = 0, length = 0;
                for (int c = 0; c < 3; c++) {
                    along += (wantLinear[c] - from[c]) * (to[c] - from[c]);
                    length += (to[c] - from[c]) * (to[c] - from[c]);
                }
                if (length == 0) continue;
                double t = along / length;
                if (t <= 0 || t >= 1) continue;
                double[] mixed = Oklab.fromLinear(from[0] + t * (to[0] - from[0]),
                    from[1] + t * (to[1] - from[1]), from[2] + t * (to[2] - from[2]));
                double cost = Oklab.distanceSq(want, mixed)
                    + SPECKLE * t * (1 - t) * Oklab.distanceSq(lab[dark], lab[light]);
                if (cost < bestCost) {
                    bestCost = cost;
                    best = new Mix(dark, light, t);
                }
            }
        }
        return best;
    }

    private String[][] diffused(int[][] cells) {
        int w = cells.length, h = cells[0].length;
        String[][] out = new String[w][h];
        double[][] here = new double[w + 2][3], below = new double[w + 2][3];
        for (int y = 0; y < h; y++) {
            int step = (y & 1) == 0 ? 1 : -1;   // every other row runs back, so the error doesn't drift one way
            for (int x = step > 0 ? 0 : w - 1; x >= 0 && x < w; x += step) {
                if (seeThrough(cells[x][y])) continue;
                double[] want = linearOf(cells[x][y] & 0xFFFFFF);
                for (int c = 0; c < 3; c++) want[c] = Math.max(0, Math.min(1, want[c] + here[x + 1][c]));
                int block = nearest(Oklab.fromLinear(want[0], want[1], want[2]));
                out[x][y] = ids[block];
                for (int c = 0; c < 3; c++) {
                    double missed = (want[c] - linear[block][c]) / 16;
                    here[x + 1 + step][c] += 7 * missed;
                    below[x + 1 - step][c] += 3 * missed;
                    below[x + 1][c] += 5 * missed;
                    below[x + 1 + step][c] += missed;
                }
            }
            double[][] done = here;
            here = below;
            below = done;
            for (double[] cell : below) Arrays.fill(cell, 0);
        }
        return out;
    }

    private int nearest(double[] want) {
        int best = 0;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < ids.length; i++) {
            double d = Oklab.pickDistanceSq(want, lab[i]);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    private int[] nearestFew(double[] want) {
        List<double[]> byDistance = new ArrayList<double[]>();
        for (int i = 0; i < ids.length; i++) byDistance.add(new double[]{Oklab.pickDistanceSq(want, lab[i]), i});
        byDistance.sort((p, q) -> Double.compare(p[0], q[0]));
        int[] out = new int[Math.min(NEAREST, ids.length)];
        for (int i = 0; i < out.length; i++) out[i] = (int) byDistance.get(i)[1];
        return out;
    }

    private static double[] linearOf(int rgb) {
        return new double[]{Oklab.toLinear(rgb >> 16 & 0xFF), Oklab.toLinear(rgb >> 8 & 0xFF), Oklab.toLinear(rgb & 0xFF)};
    }
}
