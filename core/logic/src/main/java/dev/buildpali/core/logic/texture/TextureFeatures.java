package dev.buildpali.core.logic.texture;

import dev.buildpali.core.logic.edit.Oklab;

/**
 * Measures one block face from its picture. The picture comes already in the face's orientation (as seen
 * from outside), tinted, overlays laid on, as ARGB square frames (more than one when animated).
 *
 * <ul>
 *   <li>The representative colour is the linear-light mean of the original pixels, alpha as weight;
 *       fully see-through pixels count only towards {@link FaceFeatures#aOpen}.</li>
 *   <li>Everything about pattern is measured on a 16×16 area-mean copy ({@link #GRID}), so a vanilla pixel
 *       is the unit at any pack resolution; fine detail of large packs goes to {@link FaceFeatures#dFine}.
 *       A cell less than half covered counts as open and is left out.</li>
 *   <li>Animated faces average the measures over their frames; the change between frames is
 *       {@link FaceFeatures#dAnim}.</li>
 * </ul>
 */
public final class TextureFeatures {

    /** Side of the grid patterns are measured on: one cell per vanilla pixel. */
    public static final int GRID = 16;
    /**
     * Lightness step (Oklab ×100) a border ring must keep from the inside, on the same side for 80% of
     * its cells, to count as a border. A first value; to be tuned on real packs.
     */
    public static final double BEVEL_TAU = 4.0;
    static final int MAX_BEVEL = 4;
    private static final double RING_SHARE = 0.8;

    private TextureFeatures() {}

    /** Measures square {@code frames} of {@code size}×{@code size} ARGB pixels, row by row. */
    public static FaceFeatures compute(int[][] frames, int size) {
        if (frames == null || frames.length == 0 || size <= 0) throw new IllegalArgumentException("no picture");
        for (int[] f : frames) {
            if (f == null || f.length != size * size) throw new IllegalArgumentException("frame is not " + size + "x" + size);
        }
        final int n = GRID, cells = n * n;

        // representative colour and see-through share, over all frames
        double sr = 0, sg = 0, sb = 0, sw = 0;
        long open = 0;
        for (int[] f : frames) {
            for (int p : f) {
                int alpha = p >>> 24;
                if (alpha == 0) {
                    open++;
                    continue;
                }
                double w = alpha / 255.0;
                sr += Oklab.toLinear(p >> 16) * w;
                sg += Oklab.toLinear(p >> 8) * w;
                sb += Oklab.toLinear(p) * w;
                sw += w;
            }
        }
        double aOpen = open / (double) (frames.length * (long) size * size);
        double[] rep = sw > 0 ? Oklab.fromLinear(sr / sw, sg / sw, sb / sw) : new double[]{0, 0, 0};
        int rgb = sw > 0 ? (Oklab.toSrgb(sr / sw) << 16) | (Oklab.toSrgb(sg / sw) << 8) | Oklab.toSrgb(sb / sw) : -1;

        // per frame: 16x16 linear colour + coverage, its Oklab, and the measures
        double[][] lin = new double[frames.length][];
        double[][] lab = new double[frames.length][];
        double dGlobal = 0, dLocal = 0, sSeam = 0, dFine = 0;
        for (int fi = 0; fi < frames.length; fi++) {
            lin[fi] = resample(frames[fi], size);
            lab[fi] = toLab(lin[fi]);
            dGlobal += meanDistanceTo(lab[fi], rep);
            dLocal += neighbourDistance(lab[fi], 0);
            sSeam += seamDistance(lab[fi]);
            dFine += size > n ? fineDistance(frames[fi], size) : Double.NaN;
        }
        int nf = frames.length;
        dGlobal /= nf;
        dLocal /= nf;
        sSeam /= nf;
        dFine = size > n ? dFine / nf : dLocal;

        // the frames' mean picture: what the period and the border are read from, and what is kept
        double[] meanLin = new double[cells * 4];
        for (double[] f : lin) for (int i = 0; i < meanLin.length; i++) meanLin[i] += f[i] / nf;
        double[] meanLab = toLab(meanLin);

        double[] period = period(meanLab);
        int bevel = bevel(meanLab);
        double dInternal = dLocal;
        if (bevel == 1 || bevel == 2) {
            dInternal = 0;
            for (double[] f : lab) dInternal += neighbourDistance(f, bevel);
            dInternal /= nf;
        }
        float[] frameBorder = null, frameInner = null;
        if (bevel >= 3) {
            frameBorder = ringColour(meanLin, 0, bevel - 1);
            frameInner = ringColour(meanLin, bevel, n);
        }

        double dAnim = 0;
        if (nf > 1) {
            for (int fi = 1; fi < nf; fi++) dAnim += frameChange(lab[fi - 1], lab[fi]);
            dAnim /= nf - 1;
        }

        int flags = 0;
        if (aOpen > 0) flags |= FaceFeatures.FLAG_OPEN;
        if (bevel == 2) flags |= FaceFeatures.FLAG_PANEL;
        if (bevel >= 3) flags |= FaceFeatures.FLAG_FRAME;
        if (nf > 1) flags |= FaceFeatures.FLAG_ANIMATED;

        float[] t16 = new float[cells * 3];
        for (int i = 0; i < cells * 3; i++) t16[i] = (float) meanLab[i];
        double[] spread = peakAndSkew(meanLab, rep);
        return new FaceFeatures(rgb, new float[]{(float) rep[0], (float) rep[1], (float) rep[2]}, (float) dGlobal,
            (float) spread[0], (float) spread[1],
            (float) dLocal, (float) dInternal, (float) sSeam, (float) period[0], (int) period[1], bevel,
            frameBorder, frameInner, (float) dFine, (float) aOpen, (float) dAnim, flags, t16);
    }

    /**
     * Area mean of the picture onto 16×16 cells, in linear light: per cell {r, g, b, coverage}, the colour
     * weighted by alpha. Works for any size, smaller than 16 too.
     */
    static double[] resample(int[] px, int size) {
        final int n = GRID;
        if (size % n == 0) return resampleWhole(px, size);
        double[][] wx = weights(size);
        double[] out = new double[n * n * 4];
        double cellArea = (size / (double) n) * (size / (double) n);
        for (int cy = 0; cy < n; cy++) {
            for (int cx = 0; cx < n; cx++) {
                double r = 0, g = 0, b = 0, w = 0;
                for (int sy = 0; sy < size; sy++) {
                    double oy = wx[cy][sy];
                    if (oy == 0) continue;
                    for (int sx = 0; sx < size; sx++) {
                        double ox = wx[cx][sx];
                        if (ox == 0) continue;
                        int p = px[sy * size + sx];
                        double a = (p >>> 24) / 255.0 * ox * oy;
                        if (a == 0) continue;
                        r += Oklab.toLinear(p >> 16) * a;
                        g += Oklab.toLinear(p >> 8) * a;
                        b += Oklab.toLinear(p) * a;
                        w += a;
                    }
                }
                int i = (cy * n + cx) * 4;
                if (w > 0) {
                    out[i] = r / w;
                    out[i + 1] = g / w;
                    out[i + 2] = b / w;
                }
                out[i + 3] = w / cellArea;
            }
        }
        return out;
    }

    /**
     * {@link #resample} when every cell is a whole square of pixels (16, 32, 64... px): each pixel added to its own
     * cell once, instead of every cell looking through the rows it overlaps.
     */
    private static double[] resampleWhole(int[] px, int size) {
        final int n = GRID, per = size / n;
        double[] out = new double[n * n * 4];
        double[] w = new double[n * n];
        for (int y = 0; y < size; y++) {
            int row = (y / per) * n;
            for (int x = 0; x < size; x++) {
                int p = px[y * size + x];
                int alpha = p >>> 24;
                if (alpha == 0) continue;
                double a = alpha / 255.0;
                int c = row + x / per, i = c * 4;
                out[i] += Oklab.toLinear(p >> 16) * a;
                out[i + 1] += Oklab.toLinear(p >> 8) * a;
                out[i + 2] += Oklab.toLinear(p) * a;
                w[c] += a;
            }
        }
        double cellArea = per * (double) per;
        for (int c = 0; c < n * n; c++) {
            int i = c * 4;
            if (w[c] > 0) {
                out[i] /= w[c];
                out[i + 1] /= w[c];
                out[i + 2] /= w[c];
            }
            out[i + 3] = w[c] / cellArea;
        }
        return out;
    }

    /** [cell][source pixel] → how much of the source pixel's width lies in the cell, in source pixels. */
    private static double[][] weights(int size) {
        final int n = GRID;
        double[][] w = new double[n][size];
        double step = size / (double) n;
        for (int c = 0; c < n; c++) {
            double lo = c * step, hi = (c + 1) * step;
            for (int s = (int) Math.floor(lo); s < Math.min(size, (int) Math.ceil(hi)); s++) {
                w[c][s] = Math.max(0, Math.min(hi, s + 1) - Math.max(lo, s));
            }
        }
        return w;
    }

    /** {r, g, b, coverage} cells → {L, a, b} cells, NaN L for a cell less than half covered. */
    private static double[] toLab(double[] lin) {
        int cells = lin.length / 4;
        double[] out = new double[cells * 3];
        for (int i = 0; i < cells; i++) {
            if (lin[i * 4 + 3] < 0.5) {
                out[i * 3] = Double.NaN;
                continue;
            }
            double[] c = Oklab.fromLinear(lin[i * 4], lin[i * 4 + 1], lin[i * 4 + 2]);
            out[i * 3] = c[0];
            out[i * 3 + 1] = c[1];
            out[i * 3 + 2] = c[2];
        }
        return out;
    }

    private static boolean isOpen(double[] lab, int cell) {
        return Double.isNaN(lab[cell * 3]);
    }

    private static double dist(double[] lab, int i, int j) {
        double dl = lab[i * 3] - lab[j * 3], da = lab[i * 3 + 1] - lab[j * 3 + 1], db = lab[i * 3 + 2] - lab[j * 3 + 2];
        return Math.sqrt(dl * dl + da * da + db * db);
    }

    private static double meanDistanceTo(double[] lab, double[] c) {
        double sum = 0;
        int k = 0;
        for (int i = 0; i < lab.length / 3; i++) {
            if (isOpen(lab, i)) continue;
            double dl = lab[i * 3] - c[0], da = lab[i * 3 + 1] - c[1], db = lab[i * 3 + 2] - c[2];
            sum += Math.sqrt(dl * dl + da * da + db * db);
            k++;
        }
        return k == 0 ? 0 : sum / k;
    }

    /**
     * {mean of the farthest 5% of the cells' distances from {@code c}, skew of their lightness} over the covered cells of the
     * frames' mean picture; {0, 0} for a flat face.
     */
    static double[] peakAndSkew(double[] lab, double[] c) {
        int cells = lab.length / 3;
        double[] d = new double[cells];
        double[] l = new double[cells];
        int k = 0;
        double mean = 0;
        for (int i = 0; i < cells; i++) {
            if (isOpen(lab, i)) continue;
            double dl = lab[i * 3] - c[0], da = lab[i * 3 + 1] - c[1], db = lab[i * 3 + 2] - c[2];
            d[k] = Math.sqrt(dl * dl + da * da + db * db);
            l[k] = lab[i * 3];
            mean += l[k];
            k++;
        }
        if (k == 0) return new double[]{0, 0};
        double[] sorted = java.util.Arrays.copyOf(d, k);
        java.util.Arrays.sort(sorted);
        // the mean of the farthest 5%: a percentile alone misses spots on fewer than 5% of the cells
        int top = Math.max(1, (int) Math.ceil(0.05 * k));
        double peak = 0;
        for (int i = k - top; i < k; i++) peak += sorted[i];
        peak /= top;
        mean /= k;
        double m2 = 0, m3 = 0;
        for (int i = 0; i < k; i++) {
            double v = l[i] - mean;
            m2 += v * v;
            m3 += v * v * v;
        }
        m2 /= k;
        m3 /= k;
        double skew = m2 < 0.25 ? 0 : m3 / Math.pow(m2, 1.5);   // under half a unit of spread: flat, no shape to speak of
        return new double[]{peak, skew};
    }

    /** Mean distance of right and down neighbours, both inside [crop, 15 - crop], not wrapped. */
    private static double neighbourDistance(double[] lab, int crop) {
        final int n = GRID;
        double sum = 0;
        int k = 0;
        for (int y = crop; y < n - crop; y++) {
            for (int x = crop; x < n - crop; x++) {
                int i = y * n + x;
                if (isOpen(lab, i)) continue;
                if (x + 1 < n - crop && !isOpen(lab, i + 1)) { sum += dist(lab, i, i + 1); k++; }
                if (y + 1 < n - crop && !isOpen(lab, i + n)) { sum += dist(lab, i, i + n); k++; }
            }
        }
        return k == 0 ? 0 : sum / k;
    }

    /** Mean distance across the wrapped edges: column 15 to column 0, row 15 to row 0. */
    private static double seamDistance(double[] lab) {
        final int n = GRID;
        double sum = 0;
        int k = 0;
        for (int t = 0; t < n; t++) {
            int l = t * n, r = t * n + n - 1, top = t, bottom = (n - 1) * n + t;
            if (!isOpen(lab, l) && !isOpen(lab, r)) { sum += dist(lab, l, r); k++; }
            if (!isOpen(lab, top) && !isOpen(lab, bottom)) { sum += dist(lab, top, bottom); k++; }
        }
        return k == 0 ? 0 : sum / k;
    }

    /** Mean neighbour distance at the picture's own resolution (pixels at least half opaque). */
    private static double fineDistance(int[] px, int size) {
        // each distinct colour to Oklab once (a texture has far fewer colours than pixels): a slot per pixel
        int[] slot = new int[px.length];
        ColourSlots slots = new ColourSlots(Math.min(px.length, 1 << 16));
        for (int i = 0; i < px.length; i++) slot[i] = (px[i] >>> 24) < 128 ? -1 : slots.slot(px[i] & 0xFFFFFF);
        double[] lab = slots.lab;
        double sum = 0;
        long k = 0;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int c = slot[y * size + x];
                if (c < 0) continue;
                if (x + 1 < size) {
                    int d = slot[y * size + x + 1];
                    if (d >= 0) { sum += labDistance(lab, c, d); k++; }
                }
                if (y + 1 < size) {
                    int d = slot[(y + 1) * size + x];
                    if (d >= 0) { sum += labDistance(lab, c, d); k++; }
                }
            }
        }
        return k == 0 ? 0 : sum / k;
    }

    private static double labDistance(double[] lab, int c, int d) {
        if (c == d) return 0;
        double dl = lab[c * 3] - lab[d * 3], da = lab[c * 3 + 1] - lab[d * 3 + 1], db = lab[c * 3 + 2] - lab[d * 3 + 2];
        return Math.sqrt(dl * dl + da * da + db * db);
    }

    /** Distinct 0xRRGGBB colours to slots, each slot's Oklab worked out once (open addressing). */
    private static final class ColourSlots {
        private final int[] keys;
        private final int[] index;
        private final int mask;
        double[] lab;
        private int count;

        ColourSlots(int expected) {
            int cap = Integer.highestOneBit(Math.max(16, expected * 2 - 1)) << 1;
            keys = new int[cap];
            index = new int[cap];
            java.util.Arrays.fill(keys, -1);
            mask = cap - 1;
            lab = new double[64 * 3];
        }

        int slot(int rgb) {
            int h = (rgb * 0x9E3779B1) >>> 7 & mask;
            while (keys[h] != -1) {
                if (keys[h] == rgb) return index[h];
                h = (h + 1) & mask;
            }
            keys[h] = rgb;
            index[h] = count;
            if (count * 3 + 3 > lab.length) lab = java.util.Arrays.copyOf(lab, lab.length * 2);
            double[] c = Oklab.fromRgb(rgb);
            lab[count * 3] = c[0];
            lab[count * 3 + 1] = c[1];
            lab[count * 3 + 2] = c[2];
            return count++;
        }
    }

    /**
     * {ratio, shift}: the circular autocorrelation of lightness, best over shifts 2..8 along either axis,
     * over its value at shift 0; the smallest such shift is kept. Along x, each row's own mean is taken off
     * first (and each column's along y): a pattern that doesn't change along an axis would otherwise
     * "repeat" there at every shift. Open cells count as that mean.
     */
    static double[] period(double[] lab) {
        double best = 0;
        int bestShift = 0;
        for (int axis = 0; axis < 2; axis++) {
            double[] c = alongAxis(lab, axis);
            double r0 = 0;
            for (double v : c) r0 += v * v;
            if (r0 < 1e-6) continue;
            final int n = GRID;
            for (int s = 2; s <= n / 2; s++) {
                double r = 0;
                for (int y = 0; y < n; y++) {
                    for (int x = 0; x < n; x++) {
                        int j = axis == 0 ? y * n + (x + s) % n : ((y + s) % n) * n + x;
                        r += c[y * n + x] * c[j];
                    }
                }
                r /= r0;
                if (r > best + 1e-9 || (Math.abs(r - best) <= 1e-9 && s < bestShift)) {
                    best = r;
                    bestShift = s;
                }
            }
        }
        return new double[]{Math.max(0, best), best > 0 ? bestShift : 0};
    }

    /** Lightness with each line's mean taken off: rows for axis 0 (x), columns for axis 1 (y); open cells 0. */
    private static double[] alongAxis(double[] lab, int axis) {
        final int n = GRID;
        double[] c = new double[n * n];
        for (int line = 0; line < n; line++) {
            double mean = 0;
            int k = 0;
            for (int t = 0; t < n; t++) {
                int i = axis == 0 ? line * n + t : t * n + line;
                if (!isOpen(lab, i)) { mean += lab[i * 3]; k++; }
            }
            if (k == 0) continue;
            mean /= k;
            for (int t = 0; t < n; t++) {
                int i = axis == 0 ? line * n + t : t * n + line;
                c[i] = isOpen(lab, i) ? 0 : lab[i * 3] - mean;
            }
        }
        return c;
    }

    /**
     * Border width: ring k (k = 1 outermost) counts when 80% of its cells keep at least {@link #BEVEL_TAU}
     * from the mean lightness inside it, all on the same side (lighter or darker; noise falls on both
     * sides, a bevel on one). Rings are tried from the outside and the first that fails stops the count.
     */
    static int bevel(double[] lab) {
        final int n = GRID;
        int b = 0;
        for (int k = 1; k <= MAX_BEVEL; k++) {
            double inner = 0;
            int ni = 0;
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    int i = y * n + x;
                    if (ring(x, y) >= k && !isOpen(lab, i)) { inner += lab[i * 3]; ni++; }
                }
            }
            if (ni == 0) break;
            inner /= ni;
            int cells = 0, lighter = 0, darker = 0;
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    int i = y * n + x;
                    if (ring(x, y) != k - 1 || isOpen(lab, i)) continue;
                    cells++;
                    double d = lab[i * 3] - inner;
                    if (d > BEVEL_TAU) lighter++;
                    else if (d < -BEVEL_TAU) darker++;
                }
            }
            if (cells == 0 || Math.max(lighter, darker) < RING_SHARE * cells) break;
            b = k;
        }
        return b;
    }

    /** Distance of a cell from the nearest edge: 0 for the outermost ring. */
    private static int ring(int x, int y) {
        return Math.min(Math.min(x, y), Math.min(GRID - 1 - x, GRID - 1 - y));
    }

    /** Mean colour (Oklab ×100, from the linear mean) of the covered cells with ring index in [from, to). */
    private static float[] ringColour(double[] lin, int from, int to) {
        final int n = GRID;
        double r = 0, g = 0, b = 0;
        int k = 0;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int ri = ring(x, y), i = (y * n + x) * 4;
                if (ri < from || ri >= to || lin[i + 3] < 0.5) continue;
                r += lin[i];
                g += lin[i + 1];
                b += lin[i + 2];
                k++;
            }
        }
        if (k == 0) return null;
        double[] c = Oklab.fromLinear(r / k, g / k, b / k);
        return new float[]{(float) c[0], (float) c[1], (float) c[2]};
    }

    /** Mean distance between the same cells of two frames (cells covered in both). */
    private static double frameChange(double[] p, double[] q) {
        double sum = 0;
        int k = 0;
        for (int i = 0; i < p.length / 3; i++) {
            if (isOpen(p, i) || isOpen(q, i)) continue;
            double dl = p[i * 3] - q[i * 3], da = p[i * 3 + 1] - q[i * 3 + 1], db = p[i * 3 + 2] - q[i * 3 + 2];
            sum += Math.sqrt(dl * dl + da * da + db * db);
            k++;
        }
        return k == 0 ? 0 : sum / k;
    }
}
