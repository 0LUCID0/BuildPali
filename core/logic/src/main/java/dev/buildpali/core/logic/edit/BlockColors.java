package dev.buildpali.core.logic.edit;

import java.util.Map;
import java.util.function.Predicate;

/**
 * Picking a building block by colour, from {@link PlatformBlockInfo#buildingColors()} (narrowed by
 * the player's //gtexture when it leaves any of them): FastAsyncWorldEdit's #darken, #lighten,
 * #desaturate, #saturate, #averagecolor and #anglecolor. Nearness is "redmean", as {@link ImagePalette}.
 */
public final class BlockColors {

    private BlockColors() {}

    public static int r(int rgb) { return (rgb >> 16) & 0xFF; }
    public static int g(int rgb) { return (rgb >> 8) & 0xFF; }
    public static int b(int rgb) { return rgb & 0xFF; }

    public static int rgb(double r, double g, double b) {
        return (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    private static int clamp(double v) {
        return (int) Math.max(0, Math.min(255, Math.round(v)));
    }

    /** Perceived brightness, 0..255. */
    public static double luminance(int rgb) {
        return 0.3 * r(rgb) + 0.59 * g(rgb) + 0.11 * b(rgb);
    }

    static double distance(int a, int c) {
        double mean = (r(a) + r(c)) / 2.0;
        double dr = r(a) - r(c), dg = g(a) - g(c), db = b(a) - b(c);
        return (2 + mean / 256) * dr * dr + 4 * dg * dg + (2 + (255 - mean) / 256) * db * db;
    }

    /**
     * The building block nearest {@code target} among those {@code colorOk} accepts (by colour) and
     * the player's //gtexture keeps, or null when none is left.
     */
    public static String nearest(int target, Predicate<Integer> colorOk, String playerId) {
        Map<String, Integer> palette = PlatformBlockInfo.get().buildingColors();
        Predicate<String> allowed = ImagePalette.allowed(playerId);
        if (allowed != null) {
            boolean any = false;
            for (String id : palette.keySet()) if (allowed.test(id)) { any = true; break; }
            if (!any) allowed = null;   // a //gtexture of none of these doesn't narrow them to nothing
        }
        String best = null;
        double bestD = Double.MAX_VALUE;
        for (Map.Entry<String, Integer> e : palette.entrySet()) {
            if (allowed != null && !allowed.test(e.getKey())) continue;
            if (colorOk != null && !colorOk.test(e.getValue())) continue;
            double d = distance(target, e.getValue());
            if (d < bestD) {
                bestD = d;
                best = e.getKey();
            }
        }
        return best;
    }
}
