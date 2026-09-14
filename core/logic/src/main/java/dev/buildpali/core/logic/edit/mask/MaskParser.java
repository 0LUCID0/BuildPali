package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.core.logic.edit.PlatformBlockInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parser for mask expressions — WorldEdit's syntax, plus BP's own additions.
 *
 * <h2>Syntax</h2>
 * <table>
 *   <tr><th>Expression</th><th>Description</th></tr>
 *   <tr><td>{@code stone}, {@code stone,dirt}</td><td>those blocks</td></tr>
 *   <tr><td>{@code oak_stairs[facing=north]}</td><td>that block in that state</td></tr>
 *   <tr><td>{@code ^[facing=north]}, {@code ^=[...]}</td><td>any block with those properties (strict)</td></tr>
 *   <tr><td>{@code !mask}</td><td>not the mask</td></tr>
 *   <tr><td>{@code >mask}, {@code <mask}</td><td>the block below / above matches</td></tr>
 *   <tr><td>{@code =y>64 && x<0}</td><td>expression over the block's x, y, z</td></tr>
 *   <tr><td>{@code ##wool}</td><td>block tag</td></tr>
 *   <tr><td>{@code $plains}</td><td>biome</td></tr>
 *   <tr><td>{@code %50}</td><td>random half</td></tr>
 *   <tr><td>{@code #existing #solid #air #surface #region ...}</td><td>named masks</td></tr>
 *   <tr><td>{@code mask1 mask2}, {@code mask1 & mask2}</td><td>both (WorldEdit's space, BP's &amp;)</td></tr>
 *   <tr><td>{@code mask1 | mask2}</td><td>either</td></tr>
 *   <tr><td>{@code y>64}, {@code y=64..128}</td><td>height (BP)</td></tr>
 * </table>
 *
 * <p>Anything that is not one of these and not a registered block is refused — it used to be
 * taken as a block name and silently matched nothing (or, negated, everything).</p>
 *
 * <p>Masks that read the world (neighbours, states, biomes, the selection) must be bound
 * with {@link MaskBinding} before they are tested.</p>
 *
 * @author BuildPali
 */
public final class MaskParser {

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
    /** A block id as the registry spells it, optionally namespaced. */
    private static final Pattern BLOCK_ID = Pattern.compile("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+", Pattern.CASE_INSENSITIVE);
    /** A block with a state: oak_stairs[facing=north,half=top]. */
    private static final Pattern BLOCK_WITH_STATE = Pattern.compile("((?:[a-z0-9_.-]+:)?[a-z0-9_./-]+)\\[([^\\]]*)]", Pattern.CASE_INSENSITIVE);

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
        String expr = expression.trim();
        // a whole expression mask keeps its own && and || (and spaces)
        if (expr.startsWith("=")) {
            return new ExpressionMask(expr.substring(1));
        }
        List<String> anyOf = splitTop(expr, '|', true);
        if (anyOf.size() > 1) {
            List<Mask> masks = new ArrayList<>();
            for (String part : anyOf) masks.add(parse(part));
            return CompositeMask.or(masks.toArray(new Mask[0]));
        }
        List<String> allOf = splitTop(expr, '&', true);
        if (allOf.size() > 1) {
            List<Mask> masks = new ArrayList<>();
            for (String part : allOf) masks.add(parse(part));
            return CompositeMask.and(masks.toArray(new Mask[0]));
        }
        return parseTerm(expr);
    }

    /** One &amp;/|-free term: a height mask, an expression, or space-separated masks (all must match). */
    private static Mask parseTerm(String term) {
        term = term.trim();
        if (term.isEmpty()) {
            throw new IllegalArgumentException("Empty mask (a stray & or |?)");
        }
        if (term.startsWith("=")) {
            return new ExpressionMask(term.substring(1));
        }
        Mask height = heightMask(term);
        if (height != null) return height;
        List<String> tokens = new ArrayList<>();
        for (String t : splitTop(term, ' ', false)) {
            if (!t.trim().isEmpty()) tokens.add(t.trim());
        }
        if (tokens.size() == 1) return parseToken(tokens.get(0));
        Mask[] masks = new Mask[tokens.size()];
        for (int i = 0; i < masks.length; i++) masks[i] = parseToken(tokens.get(i));
        return CompositeMask.and(masks);
    }

    /** One space-free mask. */
    private static Mask parseToken(String token) {
        if (token.isEmpty()) {
            throw new IllegalArgumentException("Empty mask");
        }
        Mask height = heightMask(token);
        if (height != null) return height;

        char c = token.charAt(0);
        String rest = token.substring(1).trim();
        switch (c) {
            case '%': {
                String pct = rest.endsWith("%") ? rest.substring(0, rest.length() - 1).trim() : rest;
                try {
                    return new PercentMask(Double.parseDouble(pct));
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Bad random mask '" + token + "' (want %50)");
                }
            }
            case '!':
                return CompositeMask.not(parseToken(rest));
            case '>':   // WorldEdit: the block below matches — "above stone"
                return new OffsetMask(0, -1, 0, parseToken(rest));
            case '<':   // the block above matches — "below stone"
                return new OffsetMask(0, 1, 0, parseToken(rest));
            case '=':
                return new ExpressionMask(rest);
            case '$': {
                if (rest.isEmpty()) throw new IllegalArgumentException("Biome mask needs a biome: $plains");
                String biome = PlatformBlockInfo.namespaced(rest);
                if (!PlatformBlockInfo.get().biomeExists(biome)) {
                    throw new IllegalArgumentException("Unknown biome: " + rest);
                }
                return new BiomeMask(biome);
            }
            case '^':
                return stateMask(token);
            case '~':   // FAWE: ~[mask][min][max] — that many of the six neighbours match
                return adjacent(rest, false, token);
            case '/':   // FAWE: /[min][max][-o] — the slope (same as #angle)
                return slope(SlopeMask.Kind.ANGLE, rest, token);
            case '{': { // FAWE: {[min][max] — that far from where the edit starts
                List<String> a = richArgs(rest);
                if (a.size() != 2) throw new IllegalArgumentException("{[min][max] — " + token);
                return new RadiusMask(intArg(a.get(0), token), intArg(a.get(1), token));
            }
            case '#':
                if (rest.startsWith("#")) {
                    String tag = rest.substring(1).trim();
                    if (tag.isEmpty()) throw new IllegalArgumentException("Tag mask needs a tag: ##wool");
                    String id = PlatformBlockInfo.namespaced(tag);
                    if (!PlatformBlockInfo.get().tagExists(id)) {
                        throw new IllegalArgumentException("Unknown block tag: ##" + tag);
                    }
                    return new TagMask(id);
                }
                return parseSpecialMask(rest);
            default:
                return blockList(token);
        }
    }

    /** {@code ^[facing=north]} or strict {@code ^=[facing=north]}. */
    private static Mask stateMask(String token) {
        boolean strict = token.startsWith("^=");
        String body = token.substring(strict ? 2 : 1).trim();
        if (!body.startsWith("[") || !body.endsWith("]")) {
            throw new IllegalArgumentException("State mask is ^[name=value,...] — '" + token
                + "' (^type is a pattern, for the block to put, not a mask)");
        }
        Map<String, String> props = BlockStateMask.parseProperties(body.substring(1, body.length() - 1));
        if (props.isEmpty()) throw new IllegalArgumentException("State mask needs a property: ^[facing=north]");
        return new BlockStateMask(null, props, strict);
    }

    /** "stone,dirt,oak_stairs[facing=north]" — every entry must be a registered block. */
    private static Mask blockList(String token) {
        List<String> plain = new ArrayList<>();
        List<Mask> stated = new ArrayList<>();
        for (String raw : splitTop(token, ',', false)) {
            String item = raw.trim();
            if (item.isEmpty()) continue;
            Matcher st = BLOCK_WITH_STATE.matcher(item);
            if (st.matches()) {
                requireBlock(st.group(1), token);
                stated.add(new BlockStateMask(st.group(1), BlockStateMask.parseProperties(st.group(2)), false));
                continue;
            }
            if (!BLOCK_ID.matcher(item).matches()) {
                throw new IllegalArgumentException("Unknown mask '" + item + "'" + hint(item));
            }
            requireBlock(item, token);
            plain.add(item);
        }
        if (plain.isEmpty() && stated.isEmpty()) {
            throw new IllegalArgumentException("Empty block list: " + token);
        }
        if (stated.isEmpty()) return new BlockMask(plain);
        List<Mask> all = new ArrayList<>(stated);
        if (!plain.isEmpty()) all.add(new BlockMask(plain));
        return CompositeMask.or(all.toArray(new Mask[0]));
    }

    private static void requireBlock(String id, String token) {
        if (!PlatformBlockInfo.get().blockExists(PlatformBlockInfo.namespaced(id))) {
            throw new IllegalArgumentException("Unknown block '" + id + "' in mask '" + token + "'");
        }
    }

    /** What the user probably meant, for the refusal message. */
    private static String hint(String item) {
        if (item.startsWith("*")) return " (random states are pattern syntax, for the block to put)";
        return " — not a block id or a known mask";
    }

    /**
     * FAWE's bracketed arguments: "[stone][1][3]" gives stone, 1, 3 (brackets inside one nest, so
     * "[oak_stairs[facing=north]]" is one). Text without brackets is a single argument ("~stone").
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
                if (depth < 0) throw new IllegalArgumentException("Stray ] in " + s);
                if (depth == 0) out.add(t.substring(start, i).trim());
            } else if (depth == 0 && !Character.isWhitespace(ch)) {
                throw new IllegalArgumentException("Arguments go in brackets, [a][b]: " + s);
            }
        }
        if (depth != 0) throw new IllegalArgumentException("Unclosed [ in " + s);
        return out;
    }

    private static int intArg(String s, String token) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Not a whole number: '" + s + "' in " + token);
        }
    }

    private static double doubleArg(String s, String token) {
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Not a number: '" + s + "' in " + token);
        }
    }

    /** FAWE's ~[mask][min][max] (all six faces) and #beside[mask][min][max] (the four sideways). */
    private static Mask adjacent(String args, boolean sideways, String token) {
        List<String> a = richArgs(args);
        if (a.isEmpty() || a.size() > 3) {
            throw new IllegalArgumentException((sideways ? "#beside" : "~") + "[mask][min][max] — " + token);
        }
        Mask inner = parse(a.get(0));
        int min = a.size() > 1 ? intArg(a.get(1), token) : -1;
        int max = a.size() > 2 ? intArg(a.get(2), token) : -1;
        if (min == -1 && max == -1) {   // FAWE: any one
            min = 1;
            max = 8;
        } else if (max == -1) {
            max = min;
        }
        return new AdjacentMask(inner, min, max, sideways);
    }

    /** FAWE's #angle / #roc / #extrema [min][max][-o]. */
    private static Mask slope(SlopeMask.Kind kind, String args, String token) {
        boolean overlay = false;
        List<String> bounds = new ArrayList<>();
        for (String a : richArgs(args)) {
            if (a.equalsIgnoreCase("-o")) overlay = true;
            else bounds.add(a);
        }
        if (bounds.size() != 2) {
            throw new IllegalArgumentException("#" + kind.name().toLowerCase(java.util.Locale.ROOT)
                + "[min][max] (degrees with d, -o for exposed blocks only) — " + token);
        }
        try {
            double[] b = SlopeMask.bounds(bounds.get(0), bounds.get(1));
            return new SlopeMask(kind, b[0], b[1], overlay);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Not an angle: " + token);
        }
    }

    /** FAWE's bracketed special masks (#angle[..], #simplex[..], #offset[x][y][z][mask] ...), or null. */
    private static Mask faweSpecial(String keyword) {
        String lower = keyword.trim().toLowerCase(java.util.Locale.ROOT);
        String token = "#" + keyword;
        if (lower.startsWith("angle[")) return slope(SlopeMask.Kind.ANGLE, keyword.substring(5), token);
        if (lower.startsWith("roc[")) return slope(SlopeMask.Kind.ROC, keyword.substring(3), token);
        if (lower.startsWith("extrema[")) return slope(SlopeMask.Kind.EXTREMA, keyword.substring(7), token);
        if (lower.startsWith("beside[")) return adjacent(keyword.substring(6), true, token);
        if (lower.startsWith("surfaceangle[")) {
            List<String> a = richArgs(keyword.substring(12));
            if (a.size() < 2 || a.size() > 3) throw new IllegalArgumentException("#surfaceangle[min][max][size] — " + token);
            return new SurfaceAngleMask(doubleArg(a.get(0), token), doubleArg(a.get(1), token),
                a.size() > 2 ? intArg(a.get(2), token) : 1);
        }
        if (lower.startsWith("simplex[")) {
            List<String> a = richArgs(keyword.substring(7));
            if (a.size() != 3) throw new IllegalArgumentException("#simplex[scale][min][max] (min, max 0..100) — " + token);
            return new SimplexMask(doubleArg(a.get(0), token), doubleArg(a.get(1), token), doubleArg(a.get(2), token));
        }
        if (lower.startsWith("offset[")) {   // FAWE's spelling of BP's #offset[dx,dy,dz]mask
            List<String> a = richArgs(keyword.substring(6));
            if (a.size() != 4) throw new IllegalArgumentException("#offset[dx][dy][dz][mask] — " + token);
            return new OffsetMask(intArg(a.get(0), token), intArg(a.get(1), token), intArg(a.get(2), token), parse(a.get(3)));
        }
        return null;
    }

    private static Mask heightMask(String s) {
        Matcher m = HEIGHT_RANGE.matcher(s);
        if (m.matches()) return Masks.heightRange(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)));
        m = HEIGHT_ABOVE.matcher(s);
        if (m.matches()) return Masks.aboveY(Integer.parseInt(m.group(1)));
        m = HEIGHT_BELOW.matcher(s);
        if (m.matches()) return Masks.belowY(Integer.parseInt(m.group(1)));
        m = HEIGHT_EXACT.matcher(s);
        if (m.matches()) {
            int y = Integer.parseInt(m.group(1));
            return Masks.heightRange(y, y);
        }
        return null;
    }

    /**
     * Splits on {@code sep} outside [] and (). With {@code skipDoubled}, "&&" / "||" are left
     * alone — they belong to expression masks.
     */
    static List<String> splitTop(String s, char sep, boolean skipDoubled) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '[' || ch == '(') {
                depth++;
            } else if ((ch == ']' || ch == ')') && depth > 0) {
                depth--;
            } else if (ch == sep && depth == 0) {
                if (skipDoubled && ((i + 1 < s.length() && s.charAt(i + 1) == sep) || (i > 0 && s.charAt(i - 1) == sep))) {
                    continue;
                }
                out.add(s.substring(start, i));
                start = i + 1;
            }
        }
        out.add(s.substring(start));
        return out;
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

        Mask fawe = faweSpecial(keyword);
        if (fawe != null) return fawe;

        switch (keyword.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "hotbar":      // FAWE: the blocks in the player's hotbar
                return new HotbarMask();
            case "xaxis":       // FAWE: the layer through where the edit starts
                return new AxisMask(0);
            case "yaxis":
                return new AxisMask(1);
            case "zaxis":
                return new AxisMask(2);
            case "solid":       // WorldEdit: blocks that stop movement (the game knows which)
                return (pos, blockId) -> blockId != null
                    && PlatformBlockInfo.get().isSolid(PlatformBlockInfo.namespaced(blockId));
            case "air":
                return Mask.AIR_ONLY;
            case "existing":    // any non-air block (WorldEdit)
                return Mask.NON_AIR;
            case "all":
            case "any":
            case "true":        // FAWE
                return Mask.ALLOW_ALL;
            case "none":
            case "false":       // FAWE
                return Mask.DENY_ALL;
            // inside the selection; WorldEdit's #dregion family re-reads it on use, which
            // binding at each command already does
            case "region":
            case "selection":
            case "sel":
            case "dregion":
            case "dselection":
            case "dsel":
                return new SelectionRegionMask();
            case "surface":     // blocks exposed to air on at least one face
            case "exposed":
                return new SurfaceMask(false);
            case "wall":        // exposed on a horizontal face
                return new SurfaceMask(true);
            case "underground": // not exposed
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
                throw new IllegalArgumentException("Unknown special mask: #" + keyword);
        }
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
        return "Mask Syntax (WorldEdit's, plus BP's):\n" +
               "  stone,dirt               - Those blocks\n" +
               "  oak_stairs[facing=north] - That block in that state\n" +
               "  ^[facing=north]          - Any block with those properties (^=[...] strict)\n" +
               "  !mask                    - Not the mask\n" +
               "  >stone / <stone          - Above stone / below stone\n" +
               "  =y>64 && x<0             - Expression over x, y, z\n" +
               "  ##wool                   - Block tag\n" +
               "  $plains                  - Biome\n" +
               "  %50                      - Random 50%\n" +
               "  #existing #solid #air    - Non-air / movement-blocking / air\n" +
               "  #surface #wall #underground - Exposed to air / sideways / not at all\n" +
               "  #region (#selection #sel) - Inside the selection\n" +
               "  #ore #natural #liquid #wood #leaves\n" +
               "  #noise[0.1,0.7]          - Perlin noise (scale, threshold)\n" +
               "  #brightness[0][4][sky?]  - Light level\n" +
               "  #offset[0,-1,0]stone     - The block at that offset matches (FAWE: #offset[0][-1][0][stone])\n" +
               "  ~[stone][1][3]           - 1 to 3 of the six neighbours are stone (FAWE; ~stone = any)\n" +
               "  #beside[stone][1][4]     - The same, the four sideways neighbours only\n" +
               "  #angle[0d][30d] (/[..])  - Ground slope, degrees or rise/run; -o exposed only (FAWE)\n" +
               "  #roc[..] #extrema[..]    - How sharply the slope bends / peaks and pits (FAWE)\n" +
               "  #surfaceangle[0][45][1]  - Surface facing within those degrees of up (FAWE)\n" +
               "  #simplex[20][40][60]     - A band of simplex noise, 0..100 (FAWE)\n" +
               "  #xaxis #yaxis #zaxis     - The layer through where the edit starts (FAWE)\n" +
               "  {[3][5]                  - 3 to 5 blocks from where the edit starts (FAWE)\n" +
               "  y>64  y<128  y=64..128   - Height\n" +
               "  a b   a & b              - Both (space or &)\n" +
               "  a | b                    - Either\n";
    }
}
