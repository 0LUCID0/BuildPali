package dev.buildpali.core.logic.edit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The block nearest a colour, for pictures made of blocks (FastAsyncWorldEdit's //img): the 16
 * concretes, 16 wools and 17 terracottas, the blocks that tile flat in one colour, each by
 * the average colour of its texture. Nearness is "redmean", a cheap weighting of the three
 * channels by how the eye tells them apart.
 */
public final class ImagePalette {

    private static final List<String> IDS = new ArrayList<String>();
    private static final List<int[]> RGB = new ArrayList<int[]>();

    static {
        add("white_concrete", 207, 213, 214); add("orange_concrete", 224, 97, 1);
        add("magenta_concrete", 169, 48, 159); add("light_blue_concrete", 36, 137, 199);
        add("yellow_concrete", 241, 175, 21); add("lime_concrete", 94, 169, 24);
        add("pink_concrete", 214, 101, 143); add("gray_concrete", 55, 58, 62);
        add("light_gray_concrete", 125, 125, 115); add("cyan_concrete", 21, 119, 136);
        add("purple_concrete", 100, 32, 156); add("blue_concrete", 45, 47, 143);
        add("brown_concrete", 96, 60, 32); add("green_concrete", 73, 91, 36);
        add("red_concrete", 142, 33, 33); add("black_concrete", 8, 10, 15);

        add("white_wool", 234, 236, 237); add("orange_wool", 241, 118, 20);
        add("magenta_wool", 190, 69, 180); add("light_blue_wool", 58, 175, 217);
        add("yellow_wool", 249, 198, 40); add("lime_wool", 112, 185, 26);
        add("pink_wool", 238, 141, 172); add("gray_wool", 63, 68, 72);
        add("light_gray_wool", 142, 142, 135); add("cyan_wool", 21, 138, 145);
        add("purple_wool", 122, 42, 173); add("blue_wool", 53, 57, 157);
        add("brown_wool", 114, 72, 41); add("green_wool", 85, 110, 28);
        add("red_wool", 161, 39, 35); add("black_wool", 21, 21, 26);

        add("terracotta", 152, 94, 68); add("white_terracotta", 210, 178, 161);
        add("orange_terracotta", 162, 84, 38); add("magenta_terracotta", 150, 88, 109);
        add("light_blue_terracotta", 113, 109, 138); add("yellow_terracotta", 186, 133, 35);
        add("lime_terracotta", 104, 118, 53); add("pink_terracotta", 162, 78, 79);
        add("gray_terracotta", 58, 42, 36); add("light_gray_terracotta", 135, 107, 98);
        add("cyan_terracotta", 87, 91, 91); add("purple_terracotta", 118, 70, 86);
        add("blue_terracotta", 74, 60, 91); add("brown_terracotta", 77, 51, 36);
        add("green_terracotta", 76, 83, 42); add("red_terracotta", 143, 61, 47);
        add("black_terracotta", 37, 23, 17);
    }

    private static void add(String id, int r, int g, int b) {
        IDS.add("minecraft:" + id);
        RGB.add(new int[]{r, g, b});
    }

    /** FastAsyncWorldEdit's //gtexture: the palette blocks a player's colours may pick from. */
    private static final Map<String, java.util.function.Predicate<String>> ALLOWED =
        new ConcurrentHashMap<String, java.util.function.Predicate<String>>();

    private ImagePalette() {}

    /** Limits {@code playerId}'s colours to the palette blocks {@code allowed} keeps; null lifts it. */
    public static void restrict(String playerId, java.util.function.Predicate<String> allowed) {
        if (allowed == null) ALLOWED.remove(playerId);
        else ALLOWED.put(playerId, allowed);
    }

    /** {@code playerId}'s //gtexture, or null when they have none. */
    public static java.util.function.Predicate<String> allowed(String playerId) {
        return playerId == null ? null : ALLOWED.get(playerId);
    }

    /** The palette as id → 0xRRGGBB (what a platform without its own colours answers with). */
    public static Map<String, Integer> colors() {
        Map<String, Integer> out = new java.util.LinkedHashMap<String, Integer>();
        for (int i = 0; i < IDS.size(); i++) {
            int[] c = RGB.get(i);
            out.put(IDS.get(i), (c[0] << 16) | (c[1] << 8) | c[2]);
        }
        return out;
    }

    /** How many palette blocks {@code allowed} keeps. */
    public static int count(java.util.function.Predicate<String> allowed) {
        int n = 0;
        for (String id : IDS) if (allowed.test(id)) n++;
        return n;
    }

    /** The block for an ARGB pixel, or null for one mostly see-through (left empty). */
    public static String forPixel(int argb) {
        return forPixel(argb, null);
    }

    /** As {@link #forPixel(int)}, from the blocks {@code playerId}'s //gtexture leaves. */
    public static String forPixel(int argb, String playerId) {
        if ((argb >>> 24) < 128) return null;
        return nearest((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, playerId);
    }

    /** The palette block whose colour is nearest r, g, b. */
    public static String nearest(int r, int g, int b) {
        return nearest(r, g, b, null);
    }

    /** As {@link #nearest(int, int, int)}, from the blocks {@code playerId}'s //gtexture leaves (all if none). */
    public static String nearest(int r, int g, int b, String playerId) {
        java.util.function.Predicate<String> allowed = playerId == null ? null : ALLOWED.get(playerId);
        if (allowed != null && count(allowed) == 0) allowed = null;
        String best = IDS.get(0);
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < IDS.size(); i++) {
            if (allowed != null && !allowed.test(IDS.get(i))) continue;
            int[] c = RGB.get(i);
            double mean = (r + c[0]) / 2.0;
            double dr = r - c[0], dg = g - c[1], db = b - c[2];
            double d = (2 + mean / 256) * dr * dr + 4 * dg * dg + (2 + (255 - mean) / 256) * db * db;
            if (d < bestD) {
                bestD = d;
                best = IDS.get(i);
            }
        }
        return best;
    }
}
