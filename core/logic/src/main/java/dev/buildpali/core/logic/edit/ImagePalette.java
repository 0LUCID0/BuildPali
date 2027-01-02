package dev.buildpali.core.logic.edit;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.api.msg.InputException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.function.Predicate;

/**
 * The block nearest a colour, for pictures made of blocks (FastAsyncWorldEdit's //img): the 16
 * concretes, 16 wools and 17 terracottas, the blocks that tile flat in one colour. Their colours are
 * the player's {@link BlockColorTable} (the pack they use, else the game's default resources); nearness
 * is {@link Oklab#pickDistanceSq}.
 */
public final class ImagePalette {

    private static final String[] NAMES = {
        "white_concrete", "orange_concrete", "magenta_concrete", "light_blue_concrete",
        "yellow_concrete", "lime_concrete", "pink_concrete", "gray_concrete",
        "light_gray_concrete", "cyan_concrete", "purple_concrete", "blue_concrete",
        "brown_concrete", "green_concrete", "red_concrete", "black_concrete",
        "white_wool", "orange_wool", "magenta_wool", "light_blue_wool",
        "yellow_wool", "lime_wool", "pink_wool", "gray_wool",
        "light_gray_wool", "cyan_wool", "purple_wool", "blue_wool",
        "brown_wool", "green_wool", "red_wool", "black_wool",
        "terracotta", "white_terracotta", "orange_terracotta", "magenta_terracotta",
        "light_blue_terracotta", "yellow_terracotta", "lime_terracotta", "pink_terracotta",
        "gray_terracotta", "light_gray_terracotta", "cyan_terracotta", "purple_terracotta",
        "blue_terracotta", "brown_terracotta", "green_terracotta", "red_terracotta",
        "black_terracotta"
    };
    private static final List<String> IDS = new ArrayList<String>();

    static {
        for (String n : NAMES) IDS.add("minecraft:" + n);
    }

    /** A table's palette: ids with a colour in it, their colours and Oklab values. */
    private static final class Palette {
        final List<String> ids = new ArrayList<String>();
        final List<Integer> rgb = new ArrayList<Integer>();
        final List<double[]> lab = new ArrayList<double[]>();
    }

    private static final Object PALETTE_KEY = new Object();

    private static Palette palette(BlockColorTable table) {
        return table.derived(PALETTE_KEY, () -> {
            Palette p = new Palette();
            for (String id : IDS) {
                int c = table.top(id);
                if (c < 0) continue;
                p.ids.add(id);
                p.rgb.add(c);
                p.lab.add(Oklab.fromRgb(c));
            }
            return p;
        });
    }

    /** FastAsyncWorldEdit's //gtexture: the palette blocks a player's colours may pick from. */
    private static final Map<String, Predicate<String>> ALLOWED =
        new ConcurrentHashMap<String, Predicate<String>>();

    private ImagePalette() {}

    /** Limits {@code playerId}'s colours to the palette blocks {@code allowed} keeps; null lifts it. */
    public static void restrict(String playerId, Predicate<String> allowed) {
        if (allowed == null) ALLOWED.remove(playerId);
        else ALLOWED.put(playerId, allowed);
    }

    /** {@code playerId}'s //gtexture, or null when they have none. */
    public static Predicate<String> allowed(String playerId) {
        return playerId == null ? null : ALLOWED.get(playerId);
    }

    private static volatile Map<String, Integer> colors;

    /** The palette as id → 0xRRGGBB in the game's default resources (what a platform without its own colours answers with). */
    public static Map<String, Integer> colors() {
        Map<String, Integer> c = colors;
        if (c == null) {
            Palette p = palette(BlockColorTable.vanilla());
            Map<String, Integer> out = new LinkedHashMap<String, Integer>();
            for (int i = 0; i < p.ids.size(); i++) out.put(p.ids.get(i), p.rgb.get(i));
            c = Collections.unmodifiableMap(out);
            colors = c;
        }
        return c;
    }

    /** Whether {@code id} is one of the flat one-colour blocks pictures are made of. */
    public static boolean isPictureBlock(String id) {
        return IDS.contains(id);
    }

    /** The blocks a {@code palette=} mask names, by id alone; null for no text. Refuses a mask that asks about a place. */
    public static Predicate<String> named(String mask) {
        if (mask == null || mask.trim().isEmpty()) return null;
        final Mask parsed = MaskParser.parse(mask);
        if (!parsed.needsOnlyTheBlockId()) {
            throw new InputException("msg.engine.palette_mask", "A palette only chooses blocks: '" + mask
                + "' asks about a place, a state or the player. Use block ids, tags or masks such as solid()", "mask", mask);
        }
        return id -> parsed.test(BlockPos3i.ZERO, id);
    }

    /** As {@link #colorsFor(String)}, or of every building block {@code named} keeps when it is given; may be empty. */
    public static Map<String, Integer> colorsFor(String playerId, Predicate<String> named) {
        if (named == null) return colorsFor(playerId);
        Map<String, Integer> out = new LinkedHashMap<String, Integer>();
        for (Map.Entry<String, Integer> e : PlatformBlockInfo.get().buildingColors(playerId).entrySet()) {
            if (named.test(e.getKey())) out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    /** The blocks {@code playerId}'s pictures are made of, id → 0xRRGGBB: what their //gtexture leaves, in their colours. */
    public static Map<String, Integer> colorsFor(String playerId) {
        Predicate<String> allowed = allowed(playerId);
        if (allowed != null && count(allowed) == 0) allowed = null;
        Palette p = palette(BlockColorTable.forPlayer(playerId));
        if (p.ids.isEmpty()) p = palette(BlockColorTable.vanilla());
        Map<String, Integer> out = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < p.ids.size(); i++) {
            if (allowed == null || allowed.test(p.ids.get(i))) out.put(p.ids.get(i), p.rgb.get(i));
        }
        return out;
    }

    /** How many palette blocks {@code allowed} keeps. */
    public static int count(Predicate<String> allowed) {
        int n = 0;
        for (String id : IDS) if (allowed.test(id)) n++;
        return n;
    }

    /** The palette block whose colour is nearest r, g, b. */
    public static String nearest(int r, int g, int b) {
        return nearest(r, g, b, null);
    }

    /** As {@link #nearest(int, int, int)}, from the blocks {@code playerId}'s //gtexture leaves (all if none), in their colours. */
    public static String nearest(int r, int g, int b, String playerId) {
        Predicate<String> allowed = playerId == null ? null : ALLOWED.get(playerId);
        if (allowed != null && count(allowed) == 0) allowed = null;
        Palette p = palette(BlockColorTable.forPlayer(playerId));
        if (p.ids.isEmpty()) p = palette(BlockColorTable.vanilla());
        double[] want = Oklab.fromRgb(((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF));
        String best = IDS.get(0);
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < p.ids.size(); i++) {
            if (allowed != null && !allowed.test(p.ids.get(i))) continue;
            double d = Oklab.pickDistanceSq(want, p.lab.get(i));
            if (d < bestD) {
                bestD = d;
                best = p.ids.get(i);
            }
        }
        return best;
    }
}
