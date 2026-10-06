package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * FAWE bracket syntax parser and special mask handler for MaskParser.
 */
public final class FaweMaskSyntax {

    private static final Pattern OFFSET_PATTERN =
        Pattern.compile("offset\\[\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*](.+)?",
                        Pattern.CASE_INSENSITIVE);
    private static final Pattern NOISE_PATTERN =
        Pattern.compile("noise\\[\\s*([\\d.]+)\\s*(?:,\\s*([\\d.]+)\\s*)?]",
                        Pattern.CASE_INSENSITIVE);
    private static final Pattern BRIGHTNESS_PATTERN =
        Pattern.compile("brightness\\[\\s*(\\d+)\\s*]\\[\\s*(\\d+)\\s*](?:\\[\\s*(sky)\\s*])?",
                        Pattern.CASE_INSENSITIVE);

    private FaweMaskSyntax() {}

    /**
     * FAWE's bracketed arguments: "[stone][1][3]" gives stone, 1, 3.
     */
    public static List<String> richArgs(String s) {
        List<String> out = new ArrayList<>();
        String t = s == null ? "" : s.trim();
        if (!t.startsWith("[")) {
            if (!t.isEmpty()) out.add(t);
            return out;
        }
        int depth = 0;
        int start = 0;
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (ch == '[') {
                if (depth == 0) start = i + 1;
                depth++;
            } else if (ch == ']') {
                depth--;
                if (depth < 0) throw new InputException("msg.parse.mask.stray", "Stray ] in " + s, "value", s);
                if (depth == 0) out.add(t.substring(start, i).trim());
            } else if (depth == 0 && !Character.isWhitespace(ch)) {
                throw new InputException("msg.parse.mask.arguments_go_brackets_b", "Arguments go in brackets, [a][b]: " + s, "value", s);
            }
        }
        if (depth != 0) throw new InputException("msg.parse.mask.unclosed", "Unclosed [ in " + s, "value", s);
        return out;
    }

    public static int intArg(String s, String token) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            throw new InputException("msg.parse.mask.not_whole_number", "Not a whole number: '" + s + "' in " + token, "value", s, "token", token);
        }
    }

    public static double doubleArg(String s, String token) {
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            throw new InputException("msg.parse.mask.not_number", "Not a number: '" + s + "' in " + token, "value", s, "token", token);
        }
    }

    /** FAWE's ~[mask][min][max] (all six faces) and #beside[mask][min][max] (the four sideways). */
    public static Mask adjacent(String args, boolean sideways, String token) {
        List<String> a = richArgs(args);
        if (a.isEmpty() || a.size() > 3) {
            throw new IllegalArgumentException((sideways ? "#beside" : "~") + "[mask][min][max] — " + token);
        }
        Mask inner = MaskParser.parse(a.get(0));
        int min = a.size() > 1 ? intArg(a.get(1), token) : -1;
        int max = a.size() > 2 ? intArg(a.get(2), token) : -1;
        if (min == -1 && max == -1) {
            min = 1;
            max = 8;
        } else if (max == -1) {
            max = min;
        }
        return new AdjacentMask(inner, min, max, sideways);
    }

    /** FAWE's #angle / #roc / #extrema [min][max][-o]. */
    public static Mask slope(SlopeMask.Kind kind, String args, String token) {
        boolean overlay = false;
        List<String> bounds = new ArrayList<>();
        for (String a : richArgs(args)) {
            if (a.equalsIgnoreCase("-o")) overlay = true;
            else bounds.add(a);
        }
        if (bounds.size() != 2) {
            throw new InputException("msg.parse.mask.min_max_degrees_with_d_o_for_exposed_blo", "#" + kind.name().toLowerCase(java.util.Locale.ROOT)
                + "[min][max] (degrees with d, -o for exposed blocks only) — " + token, "mask", kind.name().toLowerCase(java.util.Locale.ROOT), "token", token);
        }
        try {
            double[] b = SlopeMask.bounds(bounds.get(0), bounds.get(1));
            return new SlopeMask(kind, b[0], b[1], overlay);
        } catch (NumberFormatException e) {
            throw new InputException("msg.parse.mask.not_angle", "Not an angle: " + token, "token", token);
        }
    }

    /** FAWE's bracketed special masks (#angle[..], #simplex[..], #offset[x][y][z][mask] ...), or null. */
    public static Mask faweSpecial(String keyword) {
        String lower = keyword.trim().toLowerCase(java.util.Locale.ROOT);
        String token = "#" + keyword;
        if (lower.startsWith("angle[")) return slope(SlopeMask.Kind.ANGLE, keyword.substring(5), token);
        if (lower.startsWith("roc[")) return slope(SlopeMask.Kind.ROC, keyword.substring(3), token);
        if (lower.startsWith("extrema[")) return slope(SlopeMask.Kind.EXTREMA, keyword.substring(7), token);
        if (lower.startsWith("beside[")) return adjacent(keyword.substring(6), true, token);
        if (lower.startsWith("surfaceangle[")) {
            List<String> a = richArgs(keyword.substring(12));
            if (a.size() < 2 || a.size() > 3) throw new InputException("msg.parse.mask.surfaceangle_min_max_size", "#surfaceangle[min][max][size] — " + token, "token", token);
            return new SurfaceAngleMask(doubleArg(a.get(0), token), doubleArg(a.get(1), token),
                a.size() > 2 ? intArg(a.get(2), token) : 1);
        }
        if (lower.startsWith("simplex[")) {
            List<String> a = richArgs(keyword.substring(7));
            if (a.size() != 3) throw new InputException("msg.parse.mask.simplex_scale_min_max_min_max", "#simplex[scale][min][max] (min, max 0..100) — " + token, "token", token);
            return new SimplexMask(doubleArg(a.get(0), token), doubleArg(a.get(1), token), doubleArg(a.get(2), token));
        }
        if (lower.startsWith("offset[")) {
            List<String> a = richArgs(keyword.substring(6));
            if (a.size() != 4) throw new InputException("msg.parse.mask.offset_dx_dy_dz_mask", "#offset[dx][dy][dz][mask] — " + token, "token", token);
            return new OffsetMask(intArg(a.get(0), token), intArg(a.get(1), token), intArg(a.get(2), token), MaskParser.parse(a.get(3)));
        }
        return null;
    }

    /**
     * Parses special mask keywords (#offset, #noise, #brightness, #solid, etc.).
     */
    public static Mask parseSpecialMask(String keyword) {
        Matcher offsetMatcher = OFFSET_PATTERN.matcher(keyword);
        if (offsetMatcher.matches()) {
            int dx = Integer.parseInt(offsetMatcher.group(1));
            int dy = Integer.parseInt(offsetMatcher.group(2));
            int dz = Integer.parseInt(offsetMatcher.group(3));
            String innerExpr = offsetMatcher.group(4);
            Mask inner = (innerExpr != null && !innerExpr.trim().isEmpty())
                ? MaskParser.parse(innerExpr.trim())
                : Mask.NON_AIR;
            return new OffsetMask(dx, dy, dz, inner);
        }

        Matcher noiseMatcher = NOISE_PATTERN.matcher(keyword);
        if (noiseMatcher.matches()) {
            double scale     = Double.parseDouble(noiseMatcher.group(1));
            double threshold = noiseMatcher.group(2) != null
                ? Double.parseDouble(noiseMatcher.group(2))
                : 0.5;
            return new NoiseMask(scale, threshold);
        }

        Matcher brightnessMatcher = BRIGHTNESS_PATTERN.matcher(keyword);
        if (brightnessMatcher.matches()) {
            int minL = Integer.parseInt(brightnessMatcher.group(1));
            int maxL = Integer.parseInt(brightnessMatcher.group(2));
            boolean sky = "sky".equalsIgnoreCase(brightnessMatcher.group(3));
            return new BrightnessMask(minL, maxL, sky);
        }

        Mask fawe = faweSpecial(keyword);
        if (fawe != null) return fawe;

        switch (keyword.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "hotbar":
                return new HotbarMask();
            case "xaxis":
                return new AxisMask(0);
            case "yaxis":
                return new AxisMask(1);
            case "zaxis":
                return new AxisMask(2);
            case "solid":
                return (pos, blockId) -> blockId != null
                    && PlatformBlockInfo.get().isSolid(PlatformBlockInfo.namespaced(blockId));
            case "air":
                return Mask.AIR_ONLY;
            case "existing":
                return Mask.NON_AIR;
            case "all":
            case "any":
            case "true":
                return Mask.ALLOW_ALL;
            case "none":
            case "false":
                return Mask.DENY_ALL;
            case "region":
            case "selection":
            case "sel":
            case "dregion":
            case "dselection":
            case "dsel":
                return new SelectionRegionMask();
            case "surface":
            case "exposed":
                return new SurfaceMask(false);
            case "wall":
                return new SurfaceMask(true);
            case "underground":
                return new SurfaceMask(false).negate();
            case "natural":
                return new DynamicTagMask(
                    Arrays.asList("c:natural_stones", "minecraft:base_stone_overworld", "minecraft:dirt", "minecraft:sand"),
                    "stone", "dirt", "grass_block", "sand", "gravel",
                    "granite", "diorite", "andesite", "deepslate"
                );
            case "ore":
            case "ores":
                return new DynamicTagMask(
                    Arrays.asList("c:ores", "c:ores_in_ground", "minecraft:ores"),
                    "coal_ore", "iron_ore", "gold_ore", "diamond_ore",
                    "emerald_ore", "lapis_ore", "redstone_ore", "copper_ore",
                    "deepslate_coal_ore", "deepslate_iron_ore", "deepslate_gold_ore",
                    "deepslate_diamond_ore", "deepslate_emerald_ore", "deepslate_lapis_ore",
                    "deepslate_redstone_ore", "deepslate_copper_ore",
                    "nether_gold_ore", "nether_quartz_ore", "ancient_debris"
                );
            case "liquid":
            case "fluids":
                return new BlockMask("water", "lava", "flowing_water", "flowing_lava");
            case "wood":
            case "logs":
                return new DynamicTagMask(
                    Arrays.asList("minecraft:logs", "c:logs", "minecraft:logs_that_burn"),
                    "oak_log", "spruce_log", "birch_log", "jungle_log",
                    "acacia_log", "dark_oak_log", "mangrove_log", "cherry_log",
                    "crimson_stem", "warped_stem"
                );
            case "leaves":
                return new DynamicTagMask(
                    Arrays.asList("minecraft:leaves", "c:leaves"),
                    "oak_leaves", "spruce_leaves", "birch_leaves", "jungle_leaves",
                    "acacia_leaves", "dark_oak_leaves", "mangrove_leaves",
                    "cherry_leaves", "azalea_leaves", "flowering_azalea_leaves"
                );
            default:
                throw new InputException("msg.parse.mask.unknown_special_mask", "Unknown special mask: #" + keyword, "keyword", keyword);
        }
    }
}
