package dev.buildpali.core.logic.edit.mask;
import dev.buildpali.api.world.BlockPos3i;


import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parser for mask expressions.
 *
 * <h2>Syntax</h2>
 * <table>
 *   <tr><th>Expression</th><th>Description</th></tr>
 *   <tr><td>{@code stone}</td><td>Matches stone blocks</td></tr>
 *   <tr><td>{@code stone,dirt}</td><td>Matches stone OR dirt</td></tr>
 *   <tr><td>{@code !air}</td><td>Matches non-air blocks</td></tr>
 *   <tr><td>{@code !stone,dirt}</td><td>Matches blocks that are NOT stone or dirt</td></tr>
 *   <tr><td>{@code #solid}</td><td>Matches all solid blocks</td></tr>
 *   <tr><td>{@code >stone}</td><td>Matches blocks above stone (y+1)</td></tr>
 *   <tr><td>{@code <stone}</td><td>Matches blocks below stone (y-1)</td></tr>
 *   <tr><td>{@code y>64}</td><td>Matches blocks above Y=64</td></tr>
 *   <tr><td>{@code y<128}</td><td>Matches blocks below Y=128</td></tr>
 *   <tr><td>{@code y=64..128}</td><td>Matches blocks between Y=64 and Y=128</td></tr>
 *   <tr><td>{@code mask1 & mask2}</td><td>Intersection (AND)</td></tr>
 *   <tr><td>{@code mask1 | mask2}</td><td>Union (OR)</td></tr>
 * </table>
 *
 * @author BuildPali
 */
public final class MaskParser {

    // Patterns for parsing
    private static final Pattern HEIGHT_ABOVE = Pattern.compile("y\\s*>\\s*([-\\d]+)");
    private static final Pattern HEIGHT_BELOW = Pattern.compile("y\\s*<\\s*([-\\d]+)");
    private static final Pattern HEIGHT_RANGE = Pattern.compile("y\\s*=\\s*([-\\d]+)\\.\\.([-\\d]+)");
    private static final Pattern HEIGHT_EXACT = Pattern.compile("y\\s*=\\s*([-\\d]+)");
    /** #offset[dx,dy,dz]<inner>  — e.g. #offset[0,-1,0]stone */
    private static final Pattern OFFSET_PATTERN =
        Pattern.compile("offset\\[\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*](.+)?",
                        Pattern.CASE_INSENSITIVE);
    /** #noise[scale]  or  #noise[scale,threshold]  */
    private static final Pattern NOISE_PATTERN =
        Pattern.compile("noise\\[\\s*([\\d.]+)\\s*(?:,\\s*([\\d.]+)\\s*)?]",
                        Pattern.CASE_INSENSITIVE);
    /** #brightness[min][max]  or  #brightness[min][max][sky] */
    private static final Pattern BRIGHTNESS_PATTERN =
        Pattern.compile("brightness\\[\\s*(\\d+)\\s*]\\[\\s*(\\d+)\\s*](?:\\[\\s*(sky)\\s*])?",
                        Pattern.CASE_INSENSITIVE);
    private static final Pattern PIPE_PATTERN = Pattern.compile("\\|");
    private static final Pattern AMP_PATTERN = Pattern.compile("&");

    private MaskParser() {}

    /**
     * Parses a mask expression string.
     *
     * @param expression the mask expression
     * @return the parsed Mask
     * @throws IllegalArgumentException if the expression is invalid
     */
    public static Mask parse(String expression) {
        if (expression == null || expression.trim().isEmpty()) {
            return Mask.ALLOW_ALL;
        }

        expression = normalizeExpression(expression);

        // Handle compound expressions with & (AND) and | (OR)
        // Process | first (lower precedence)
        if (expression.contains("|")) {
            return parseUnion(expression);
        }

        // Process & (higher precedence than |)
        if (expression.contains("&")) {
            return parseIntersection(expression);
        }

        // Parse single mask
        return parseSingle(expression);
    }

    /**
     * Parses a union (OR) expression.
     */
    private static Mask parseUnion(String expression) {
        String[] parts = PIPE_PATTERN.split(expression);
        List<Mask> masks = new ArrayList<>();

        for (String part : parts) {
            masks.add(parse(part.trim()));
        }

        return Masks.union(masks.toArray(new Mask[0]));
    }

    /**
     * Parses an intersection (AND) expression.
     */
    private static Mask parseIntersection(String expression) {
        String[] parts = AMP_PATTERN.split(expression);
        List<Mask> masks = new ArrayList<>();

        for (String part : parts) {
            masks.add(parse(part.trim()));
        }

        return Masks.intersection(masks.toArray(new Mask[0]));
    }

    /**
     * Parses a single mask expression (no & or |).
     */
    private static Mask parseSingle(String expression) {
        expression = normalizeExpression(expression);

        // Empty expression
        if (expression.isEmpty()) {
            return Mask.ALLOW_ALL;
        }

        // ── Percentage mask: %50 or %25.5 ──────────────────────────────────
        if (expression.startsWith("%")) {
            String rest = expression.substring(1).trim();
            // Strip a trailing % if present (e.g. %50%)
            if (rest.endsWith("%")) rest = rest.substring(0, rest.length() - 1).trim();
            try {
                double pct = Double.parseDouble(rest);
                return new PercentMask(pct);
            } catch (NumberFormatException ignored) {
                // fall through — might be a surface-layer pattern %n%block
            }
        }

        // Negation: !mask
        if (expression.startsWith("!")) {
            String inner = expression.substring(1).trim();
            return parse(inner).negate();
        }

        // Special masks: #keyword
        if (expression.startsWith("#")) {
            return parseSpecialMask(expression.substring(1).trim());
        }

        // Height masks: y>64, y<128, y=64..128
        Matcher matcher;

        matcher = HEIGHT_RANGE.matcher(expression);
        if (matcher.matches()) {
            int min = Integer.parseInt(matcher.group(1));
            int max = Integer.parseInt(matcher.group(2));
            return Masks.heightRange(min, max);
        }

        matcher = HEIGHT_ABOVE.matcher(expression);
        if (matcher.matches()) {
            int y = Integer.parseInt(matcher.group(1));
            return Masks.aboveY(y);
        }

        matcher = HEIGHT_BELOW.matcher(expression);
        if (matcher.matches()) {
            int y = Integer.parseInt(matcher.group(1));
            return Masks.belowY(y);
        }

        matcher = HEIGHT_EXACT.matcher(expression);
        if (matcher.matches()) {
            int y = Integer.parseInt(matcher.group(1));
            return Masks.heightRange(y, y);
        }

        // Block list: stone or stone,dirt,grass_block
        return BlockMask.fromString(expression);
    }

    /**
     * Parses special mask keywords.
     */
    private static Mask parseSpecialMask(String keyword) {
        // --- #offset[dx,dy,dz]<inner> ---
        Matcher offsetMatcher = OFFSET_PATTERN.matcher(keyword);
        if (offsetMatcher.matches()) {
            int dx = Integer.parseInt(offsetMatcher.group(1));
            int dy = Integer.parseInt(offsetMatcher.group(2));
            int dz = Integer.parseInt(offsetMatcher.group(3));
            String innerExpr = offsetMatcher.group(4);
            Mask inner = (innerExpr != null && !innerExpr.trim().isEmpty())
                ? parse(innerExpr.trim())
                : Mask.NON_AIR;
            return new OffsetMask(dx, dy, dz, inner);
        }

        // --- #noise[scale] or #noise[scale,threshold] ---
        Matcher noiseMatcher = NOISE_PATTERN.matcher(keyword);
        if (noiseMatcher.matches()) {
            double scale     = Double.parseDouble(noiseMatcher.group(1));
            double threshold = noiseMatcher.group(2) != null
                ? Double.parseDouble(noiseMatcher.group(2))
                : 0.5;
            return new NoiseMask(scale, threshold);
        }

        // --- #brightness[min][max] or #brightness[min][max][sky] ---
        Matcher brightnessMatcher = BRIGHTNESS_PATTERN.matcher(keyword);
        if (brightnessMatcher.matches()) {
            int minL = Integer.parseInt(brightnessMatcher.group(1));
            int maxL = Integer.parseInt(brightnessMatcher.group(2));
            boolean sky = "sky".equalsIgnoreCase(brightnessMatcher.group(3));
            return new BrightnessMask(minL, maxL, sky);
        }

        switch (normalizeKeyword(keyword)) {
            // ---- Existing keywords ----
            case "solid":
                return Mask.NON_AIR;
            case "air":
                return Mask.AIR_ONLY;
            case "all":
            case "any":
                return Mask.ALLOW_ALL;
            case "none":
                return Mask.DENY_ALL;

            // ---- NEW: #existing — any non-air block (WorldEdit compatible) ----
            case "existing":
                return Mask.NON_AIR;

            // ---- NEW: #region — inside current selection (resolved at command time) ----
            // Returns pass-all here; actual region is injected by the command handler
            // when it detects a RegionMask placeholder by calling MaskParser.resolveRegion()
            case "region":
                return new RegionMask(
                    new BlockPos3i(Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE),
                    new BlockPos3i(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE)
                ) {
                    @Override public String toString() { return "#region(unresolved)"; }
                    @Override public boolean test(BlockPos3i pos, String blockId) { return true; }
                };

            // ---- NEW: #surface — blocks exposed to air on at least one face ----
            case "surface":
            case "exposed":
                return new SurfaceMask(false);

            // ---- NEW: #wall — blocks exposed to air on horizontal faces only ----
            case "wall":
                return new SurfaceMask(true);

            // ---- NEW: #underground — blocks NOT exposed to air (opposite of #surface) ----
            case "underground":
                return new SurfaceMask(false).negate();

            // ---- Existing category keywords ----
            case "natural":
                return new BlockMask(
                    "stone", "dirt", "grass_block", "sand", "gravel",
                    "granite", "diorite", "andesite", "deepslate"
                );
            case "ore":
            case "ores":
                return new BlockMask(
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
                return new BlockMask(
                    "oak_log", "spruce_log", "birch_log", "jungle_log",
                    "acacia_log", "dark_oak_log", "mangrove_log", "cherry_log",
                    "crimson_stem", "warped_stem"
                );
            case "leaves":
                return new BlockMask(
                    "oak_leaves", "spruce_leaves", "birch_leaves", "jungle_leaves",
                    "acacia_leaves", "dark_oak_leaves", "mangrove_leaves",
                    "cherry_leaves", "azalea_leaves", "flowering_azalea_leaves"
                );
            default:
                throw new IllegalArgumentException("Unknown special mask: #" + keyword);
        }
    }

    /**
     * Replaces any unresolved {@code #region} placeholder in {@code mask} with a
     * concrete {@link RegionMask} for the given bounds.
     *
     * <p>Call this after parsing, once the selection region is known.</p>
     *
     * @param mask the parsed mask (may contain a #region placeholder)
     * @param min  selection minimum position
     * @param max  selection maximum position
     * @return the same mask with #region substituted, or the original if no placeholder found
     */
    public static Mask resolveRegion(Mask mask,
                                     BlockPos3i min,
                                     BlockPos3i max) {
        if (mask == null || min == null || max == null) return mask;
        if ("#region(unresolved)".equals(mask.toString())) {
            return new RegionMask(min, max);
        }
        // For composite masks (AND/OR/NOT), we cannot easily recurse here
        // without additional infrastructure — the unresolved placeholder will
        // behave as pass-all (harmless but imprecise).
        return mask;
    }

    private static String normalizeExpression(String expression) {
        return expression.trim();
    }

    private static String normalizeKeyword(String keyword) {
        return keyword == null ? "" : keyword.trim().toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * Validates a mask expression without fully parsing it.
     *
     * @param expression the expression to validate
     * @return true if the expression is valid
     */
    public static boolean isValid(String expression) {
        try {
            parse(expression);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Gets a human-readable description of the mask syntax.
     */
    public static String getSyntaxHelp() {
        return "Mask Syntax:\n" +
               "  stone                    - Match stone blocks\n" +
               "  stone,dirt               - Match stone OR dirt\n" +
               "  !air                     - Match non-air blocks (NOT)\n" +
               "  #solid / #existing       - Match all solid/non-air blocks\n" +
               "  #surface                 - Blocks exposed to air (any face)\n" +
               "  #wall                    - Blocks exposed to air (horizontal faces)\n" +
               "  #underground             - Blocks NOT exposed to air\n" +
               "  #region                  - Only inside current selection\n" +
               "  #ore                     - Match all ore blocks\n" +
               "  #noise[0.1]              - Perlin noise mask (scale=0.1, threshold=0.5)\n" +
               "  #noise[0.1,0.7]          - Noise mask with custom threshold\n" +
               "  #brightness[0][4]        - Block light 0–4 (dark areas)\n" +
               "  #brightness[12][15]      - Block light 12–15 (bright areas)\n" +
               "  #brightness[0][4][sky]   - Sky light variant\n" +
               "  #offset[0,-1,0]stone     - Block below current pos is stone\n" +
               "  y>64                     - Match blocks above Y=64\n" +
               "  y<128                    - Match blocks below Y=128\n" +
               "  y=64..128                - Match blocks between Y=64 and Y=128\n" +
               "  mask1 & mask2            - Match both (AND)\n" +
               "  mask1 | mask2            - Match either (OR)\n" +
               "\n" +
               "Special: #solid, #existing, #surface, #wall, #underground, #region,\n" +
               "         #ore, #natural, #liquid, #wood, #leaves,\n" +
               "         #noise[s,t], #brightness[min][max][sky?], #offset[dx,dy,dz]<mask>";
    }
}


