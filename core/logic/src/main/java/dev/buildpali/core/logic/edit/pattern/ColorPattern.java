package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.BlockColors;
import dev.buildpali.core.logic.edit.ImagePalette;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * FastAsyncWorldEdit's {@code #color} pattern: the block nearest a colour — {@code #color:ff0000},
 * {@code #color:255,0,0}, {@code #color:red} (a dye's colour), or with brackets,
 * {@code #color[ff0000]}. It picks from all the building blocks, in the colours the player's pack draws them,
 * preferring one-coloured blocks ({@link BlockColors#nearestFlat}), or from the part of them the player's
 * //gtexture leaves; pictures ({@link ImagePalette}) keep to the flat concretes, wools and terracottas.
 */
public final class ColorPattern implements Pattern {

    private static final Map<String, int[]> DYES = new HashMap<String, int[]>();

    static {
        dye("white", 207, 213, 214); dye("orange", 224, 97, 1); dye("magenta", 169, 48, 159);
        dye("light_blue", 36, 137, 199); dye("yellow", 241, 175, 21); dye("lime", 94, 169, 24);
        dye("pink", 214, 101, 143); dye("gray", 55, 58, 62); dye("light_gray", 125, 125, 115);
        dye("cyan", 21, 119, 136); dye("purple", 100, 32, 156); dye("blue", 45, 47, 143);
        dye("brown", 96, 60, 32); dye("green", 73, 91, 36); dye("red", 142, 33, 33); dye("black", 8, 10, 15);
    }

    private static void dye(String name, int r, int g, int b) {
        DYES.put(name, new int[]{r, g, b});
    }

    private final int r, g, b;
    private final PatternParser.BlockResolver blocks;
    private final Map<String, Block> resolved = new HashMap<String, Block>();
    /**
     * The block picked for each player ("" for none), worked out on the pattern's first block for them: the pick looks
     * through every building block (with another mod's thousands, milliseconds), and a set places a million.
     */
    private final Map<String, Block> picked = new HashMap<String, Block>();

    private ColorPattern(int[] rgb, PatternParser.BlockResolver blocks) {
        this.r = rgb[0];
        this.g = rgb[1];
        this.b = rgb[2];
        this.blocks = blocks;
    }

    static ColorPattern fromRgb(int[] rgb, PatternParser.BlockResolver blocks) {
        return new ColorPattern(rgb, blocks);
    }

    /**
     * @param spec what follows "#color": ":ff0000", "[ff0000]", ":255,0,0", ":red"
     * @throws IllegalArgumentException when it isn't a colour
     */
    public static ColorPattern parse(String spec, PatternParser.BlockResolver blocks) {
        String s = spec.trim();
        if (s.startsWith(":")) s = s.substring(1);
        else if (s.startsWith("[") && s.endsWith("]")) s = s.substring(1, s.length() - 1);
        else throw new InputException("msg.parse.pattern.color_takes_color_color_ff_color_color", "#color takes a colour: #color:ff0000, #color:255,0,0 or #color:red");
        return new ColorPattern(rgb(s.trim().toLowerCase(Locale.ROOT)), blocks);
    }

    static int[] rgb(String s) {
        int[] dye = DYES.get(s);
        if (dye != null) return dye;
        String[] parts = s.split(",");
        try {
            if (parts.length == 3) {
                int[] c = {Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()), Integer.parseInt(parts[2].trim())};
                for (int v : c) if (v < 0 || v > 255) throw new InputException("msg.parse.pattern.color_s_parts_are", "a colour's parts are 0 to 255: " + s, "value", s);
                return c;
            }
            String hex = s.startsWith("#") ? s.substring(1) : s;
            if (hex.length() == 6) {
                int v = Integer.parseInt(hex, 16);
                return new int[]{(v >> 16) & 0xFF, (v >> 8) & 0xFF, v & 0xFF};
            }
        } catch (NumberFormatException ignored) {
            // falls through to the refusal
        }
        throw new InputException("msg.parse.pattern.not_color_ff_dye_s_name", "not a colour: " + s + " (ff0000, 255,0,0 or a dye's name)", "value", s);
    }

    @Override
    public String getId() {
        return "color";
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        String player = ctx != null && ctx.getPlayer() != null ? ctx.getPlayer().getUniqueId().toString() : null;
        String key = player == null ? "" : player;
        synchronized (resolved) {
            if (picked.containsKey(key)) return picked.get(key);
            String id = BlockColors.nearestFlat((r << 16) | (g << 8) | b, player);
            if (id == null) id = ImagePalette.nearest(r, g, b, player);
            Block block = resolved.get(id);
            if (block == null) {
                block = blocks.resolve(id);
                if (block != null) resolved.put(id, block);
            }
            picked.put(key, block);
            return block;
        }
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "color(%02x%02x%02x)", r, g, b);
    }
}
