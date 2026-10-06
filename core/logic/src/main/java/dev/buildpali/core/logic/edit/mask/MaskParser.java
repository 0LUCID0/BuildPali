package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.msg.InputException;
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
            throw new InputException("msg.parse.mask.empty_mask_stray", "Empty mask (a stray & or |?)");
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
            throw new InputException("msg.parse.mask.empty_mask", "Empty mask");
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
                    throw new InputException("msg.parse.mask.bad_random_mask_want", "Bad random mask '" + token + "' (want %50)", "token", token);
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
                if (rest.isEmpty()) throw new InputException("msg.parse.mask.biome_mask_needs_biome_plains", "Biome mask needs a biome: $plains");
                String biome = PlatformBlockInfo.namespaced(rest);
                if (!PlatformBlockInfo.get().biomeExists(biome)) {
                    throw new InputException("msg.parse.mask.unknown_biome", "Unknown biome: " + rest, "biome", rest);
                }
                return new BiomeMask(biome);
            }
            case '^':
                return stateMask(token);
            case '~':   // FAWE: ~[mask][min][max] — that many of the six neighbours match
                return FaweMaskSyntax.adjacent(rest, false, token);
            case '/':   // FAWE: /[min][max][-o] — the slope (same as #angle)
                return FaweMaskSyntax.slope(SlopeMask.Kind.ANGLE, rest, token);
            case '{': { // FAWE: {[min][max] — that far from where the edit starts
                List<String> a = FaweMaskSyntax.richArgs(rest);
                if (a.size() != 2) throw new InputException("msg.parse.mask.min_max", "{[min][max] — " + token, "token", token);
                return new RadiusMask(FaweMaskSyntax.intArg(a.get(0), token), FaweMaskSyntax.intArg(a.get(1), token));
            }
            case '#':
                if (rest.startsWith("#")) {
                    String tag = rest.substring(1).trim();
                    if (tag.isEmpty()) throw new InputException("msg.parse.mask.tag_mask_needs_tag_wool", "Tag mask needs a tag: ##wool");
                    String id = PlatformBlockInfo.namespaced(tag);
                    if (!PlatformBlockInfo.get().tagExists(id)) {
                        throw new InputException("msg.parse.mask.unknown_block_tag", "Unknown block tag: ##" + tag, "tag", tag);
                    }
                    return new TagMask(id);
                }
                return FaweMaskSyntax.parseSpecialMask(rest);
            default:
                return blockList(token);
        }
    }

    /** {@code ^[facing=north]} or strict {@code ^=[facing=north]}. */
    private static Mask stateMask(String token) {
        boolean strict = token.startsWith("^=");
        String body = token.substring(strict ? 2 : 1).trim();
        if (!body.startsWith("[") || !body.endsWith("]")) {
            throw new InputException("msg.parse.mask.state_mask_name_value_type_pattern_for_b", "State mask is ^[name=value,...] — '" + token
                + "' (^type is a pattern, for the block to put, not a mask)", "token", token);
        }
        Map<String, String> props = BlockStateMask.parseProperties(body.substring(1, body.length() - 1));
        if (props.isEmpty()) throw new InputException("msg.parse.mask.state_mask_needs_property_facing_north", "State mask needs a property: ^[facing=north]");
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
                throw new InputException(item.startsWith("*") ? "msg.parse.mask.unknown_mask_random_states" : "msg.parse.mask.unknown_mask",
                "Unknown mask '" + item + "'" + hint(item), "item", item);
            }
            requireBlock(item, token);
            plain.add(item);
        }
        if (plain.isEmpty() && stated.isEmpty()) {
            throw new InputException("msg.parse.mask.empty_block_list", "Empty block list: " + token, "token", token);
        }
        if (stated.isEmpty()) return new BlockMask(plain);
        List<Mask> all = new ArrayList<>(stated);
        if (!plain.isEmpty()) all.add(new BlockMask(plain));
        return CompositeMask.or(all.toArray(new Mask[0]));
    }

    private static void requireBlock(String id, String token) {
        if (!PlatformBlockInfo.get().blockExists(PlatformBlockInfo.namespaced(id))) {
            throw new InputException("msg.parse.mask.unknown_block_mask", "Unknown block '" + id + "' in mask '" + token + "'", "id", id, "token", token);
        }
    }

    /** What the user probably meant, for the refusal message. */
    private static String hint(String item) {
        if (item.startsWith("*")) return " (random states are pattern syntax, for the block to put)";
        return " — not a block id or a known mask";
    }

    /**
     * FAWE's bracketed arguments: "[stone][1][3]" gives stone, 1, 3.
     */
    public static List<String> richArgs(String s) {
        return FaweMaskSyntax.richArgs(s);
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
        return FaweMaskSyntax.parseSpecialMask(keyword);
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
