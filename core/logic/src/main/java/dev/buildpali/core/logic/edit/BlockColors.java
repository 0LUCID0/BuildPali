package dev.buildpali.core.logic.edit;

import java.util.Map;
import java.util.function.Predicate;

/**
 * Picking a building block by colour, from {@link PlatformBlockInfo#buildingColors(String)} (narrowed by
 * the player's //gtexture when it leaves any of them): FastAsyncWorldEdit's #darken, #lighten,
 * #desaturate, #saturate, #averagecolor and #anglecolor. Nearness ({@link Oklab#pickDistanceSq}) and brightness are {@link Oklab}'s.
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

    /** Perceived brightness (Oklab lightness), 0..255. */
    public static double luminance(int rgb) {
        return Oklab.lightness(rgb) * 2.55;
    }

    /**
     * The building block nearest {@code target} among those {@code colorOk} accepts (by colour) and
     * the player's //gtexture keeps, or null when none is left.
     */
    public static String nearest(int target, Predicate<Integer> colorOk, String playerId) {
        Map<String, Integer> palette = PlatformBlockInfo.get().buildingColors(playerId);
        Predicate<String> allowed = ImagePalette.allowed(playerId);
        if (allowed != null) {
            boolean any = false;
            for (String id : palette.keySet()) if (allowed.test(id)) { any = true; break; }
            if (!any) allowed = null;   // a //gtexture of none of these doesn't narrow them to nothing
        }
        double[] want = Oklab.fromRgb(target);
        String best = null;
        double bestD = Double.MAX_VALUE;
        for (Map.Entry<String, Integer> e : palette.entrySet()) {
            if (allowed != null && !allowed.test(e.getKey())) continue;
            if (colorOk != null && !colorOk.test(e.getValue())) continue;
            double d = Oklab.pickDistanceSq(want, Oklab.fromRgbCached(e.getValue()));
            if (d < bestD) {
                bestD = d;
                best = e.getKey();
            }
        }
        return best;
    }

    /** Colour units one unit of a block's contrast costs when a flat colour is wanted. */
    public static final double FLAT_WEIGHT = 2;
    /** The contrast taken for a block no table measured (another mod's): a little patterned. */
    static final double UNKNOWN_CONTRAST = 3;

    /**
     * The building block for a flat colour ({@code #color}): nearest {@code target} by the block-picking distance,
     * plus {@link #FLAT_WEIGHT} times its contrast squared, so a one-coloured block wins at an equal colour and a
     * patterned one only when it is much nearer. From all the building blocks in {@code playerId}'s colours, kept to
     * their //gtexture; null when none is left.
     */
    public static String nearestFlat(int target, String playerId) {
        Map<String, Integer> palette = PlatformBlockInfo.get().buildingColors(playerId);
        Predicate<String> allowed = ImagePalette.allowed(playerId);
        if (allowed != null) {
            boolean any = false;
            for (String id : palette.keySet()) if (allowed.test(id)) { any = true; break; }
            if (!any) allowed = null;
        }
        BlockColorTable mine = BlockColorTable.forPlayer(playerId), base = BlockColorTable.vanilla();
        double[] want = Oklab.fromRgb(target);
        String best = null;
        double bestD = Double.MAX_VALUE;
        for (Map.Entry<String, Integer> e : palette.entrySet()) {
            if (allowed != null && !allowed.test(e.getKey())) continue;
            double c = mine.contrast(e.getKey());
            if (c < 0) c = base.contrast(e.getKey());
            if (c < 0) c = UNKNOWN_CONTRAST;
            double flat = FLAT_WEIGHT * c;
            double d = Oklab.pickDistanceSq(want, Oklab.fromRgbCached(e.getValue())) + flat * flat;
            if (d < bestD) {
                bestD = d;
                best = e.getKey();
            }
        }
        return best;
    }
}
