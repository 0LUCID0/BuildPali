package dev.buildpali.core.logic.edit;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The one colour model every "nearest block by colour" choice uses (image blocks, colour patterns,
 * the client's gradients and colour filter). Colours are compared in Oklab scaled by 100 — L runs
 * 0 (black) .. 100 (white) and the distance between two colours is about how different the eye
 * finds them, so one unit is the same step anywhere. Averages of pixels are taken in linear light
 * ({@link Mean}), which is how light mixes; the eye-scaled steps (mix, lighter, greyer) are taken
 * in Oklab. Choosing a block for a colour uses {@link #pickDistanceSq}, which leans on hue.
 *
 * <p>Conversion follows Björn Ottosson's published sRGB → Oklab matrices.
 */
public final class Oklab {

    private static final double[] TO_LINEAR = new double[256];
    private static final Map<Integer, double[]> CACHE = new ConcurrentHashMap<Integer, double[]>();
    private static final int CACHE_LIMIT = 4096;

    static {
        for (int i = 0; i < 256; i++) {
            double c = i / 255.0;
            TO_LINEAR[i] = c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
        }
    }

    private Oklab() {}

    /** An 8-bit sRGB channel as linear light, 0..1. */
    public static double toLinear(int channel) {
        return TO_LINEAR[channel & 0xFF];
    }

    /** Linear light 0..1 back to an 8-bit sRGB channel (clamped). */
    public static int toSrgb(double linear) {
        double l = Math.max(0, Math.min(1, linear));
        double c = l <= 0.0031308 ? 12.92 * l : 1.055 * Math.pow(l, 1 / 2.4) - 0.055;
        return (int) Math.round(c * 255);
    }

    /** 0xRRGGBB as {L, a, b} (×100). */
    public static double[] fromRgb(int rgb) {
        return fromLinear(toLinear(rgb >> 16), toLinear(rgb >> 8), toLinear(rgb));
    }

    /**
     * As {@link #fromRgb(int)}, kept for colours asked about again and again (a palette's
     * entries); don't use it for arbitrary pixels. The returned array is shared: don't change it.
     */
    public static double[] fromRgbCached(int rgb) {
        Integer key = rgb & 0xFFFFFF;
        double[] lab = CACHE.get(key);
        if (lab == null) {
            lab = fromRgb(key);
            if (CACHE.size() < CACHE_LIMIT) CACHE.put(key, lab);
        }
        return lab;
    }

    /** Linear-light r, g, b (0..1) as {L, a, b} (×100). */
    public static double[] fromLinear(double r, double g, double b) {
        double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
        double m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
        double s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
        return new double[]{
            100 * (0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s),
            100 * (1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s),
            100 * (0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s)};
    }

    /**
     * {L, a, b} (×100) as 0xRRGGBB. A colour sRGB can't show keeps its lightness and hue and loses
     * colourfulness until it fits, so "half as light" stays half as light.
     */
    public static int toRgb(double L, double a, double b) {
        double[] lin = new double[3];
        if (linear(L, a, b, lin)) return pack(lin);
        if (L <= 0) return 0x000000;
        if (L >= 100) return 0xFFFFFF;
        double lo = 0, hi = 1;
        for (int i = 0; i < 20; i++) {
            double mid = (lo + hi) / 2;
            if (linear(L, a * mid, b * mid, lin)) lo = mid;
            else hi = mid;
        }
        linear(L, a * lo, b * lo, lin);
        return pack(lin);
    }

    /** Fills {@code out} with linear r, g, b; whether all three are inside 0..1. */
    private static boolean linear(double L, double a, double b, double[] out) {
        L /= 100;
        a /= 100;
        b /= 100;
        double l = L + 0.3963377774 * a + 0.2158037573 * b;
        double m = L - 0.1055613458 * a - 0.0638541728 * b;
        double s = L - 0.0894841775 * a - 1.2914855480 * b;
        l = l * l * l;
        m = m * m * m;
        s = s * s * s;
        out[0] = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s;
        out[1] = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s;
        out[2] = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s;
        final double eps = 1e-7;
        for (double v : out) if (v < -eps || v > 1 + eps) return false;
        return true;
    }

    private static int pack(double[] lin) {
        return (toSrgb(lin[0]) << 16) | (toSrgb(lin[1]) << 8) | toSrgb(lin[2]);
    }

    /** How far apart two colours look (Oklab ×100; black to white is 100). */
    public static double distance(int rgb1, int rgb2) {
        return Math.sqrt(distanceSq(fromRgb(rgb1), fromRgb(rgb2)));
    }

    /** Squared distance of two {L, a, b}; enough to rank which is nearer. */
    public static double distanceSq(double[] p, double[] q) {
        double dl = p[0] - q[0], da = p[1] - q[1], db = p[2] - q[2];
        return dl * dl + da * da + db * db;
    }

    /**
     * Distance for choosing a block for a colour: lightness counts half and hue twice. Blocks come
     * in few lightnesses (no red block is as light as pure red), and a block of the wrong hue
     * stands out more than one a little lighter or darker, so pure red picks a red block, not the
     * orange one that is nearer by {@link #distance}. Squared; enough to rank.
     */
    public static double pickDistanceSq(double[] p, double[] q) {
        double dl = (p[0] - q[0]) / 2, da = p[1] - q[1], db = p[2] - q[2];
        double dc = Math.sqrt(p[1] * p[1] + p[2] * p[2]) - Math.sqrt(q[1] * q[1] + q[2] * q[2]);
        double dh2 = Math.max(0, da * da + db * db - dc * dc);
        return dl * dl + dc * dc + 4 * dh2;
    }

    /** Lightness, 0 (black) .. 100 (white). */
    public static double lightness(int rgb) {
        return fromRgbCached(rgb)[0];
    }

    /** The colour {@code t} of the way from {@code from} to {@code to} (0 = from, 1 = to), in even steps to the eye. */
    public static int mix(int from, int to, double t) {
        double[] p = fromRgb(from), q = fromRgb(to);
        return toRgb(p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t, p[2] + (q[2] - p[2]) * t);
    }

    /** The colour with its lightness times {@code factor}, hue and colourfulness kept. */
    public static int scaleLightness(int rgb, double factor) {
        double[] p = fromRgb(rgb);
        return toRgb(p[0] * factor, p[1], p[2]);
    }

    /** The colour with its colourfulness times {@code factor} (0 = grey of the same lightness). */
    public static int scaleChroma(int rgb, double factor) {
        double[] p = fromRgb(rgb);
        return toRgb(p[0], p[1] * factor, p[2] * factor);
    }

    /** The average of many pixels, taken in linear light. */
    public static final class Mean {
        private double r, g, b;
        private long n;

        /** Adds an 8-bit sRGB pixel. */
        public void add(int red, int green, int blue) {
            r += toLinear(red);
            g += toLinear(green);
            b += toLinear(blue);
            n++;
        }

        public boolean isEmpty() {
            return n == 0;
        }

        /** The average as 0xRRGGBB, or -1 when nothing was added. */
        public int rgb() {
            if (n == 0) return -1;
            return (toSrgb(r / n) << 16) | (toSrgb(g / n) << 8) | toSrgb(b / n);
        }
    }
}
