package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.core.logic.util.InputDepth;
import dev.buildpali.api.command.syntax.QuotedLiteral;
import dev.buildpali.core.logic.edit.UserFunctions;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parser for BuildPali masks: Minecraft's own block notation joined by programming logic (| & ^ ! ( )), so a mask
 * reads like a block id and a condition; WorldEdit's forms come in through {@link WorldEditMasks}.
 *
 * <h2>Syntax</h2>
 * <table>
 *   <tr><th>Expression</th><th>Description</th></tr>
 *   <tr><td>{@code stone}, {@code stone|dirt}</td><td>those blocks</td></tr>
 *   <tr><td>{@code oak_stairs[facing=north]}</td><td>that block in that state</td></tr>
 *   <tr><td>{@code [facing=north]}, {@code [waterlogged]}</td><td>any block with those properties / that property</td></tr>
 *   <tr><td>{@code #logs}</td><td>block tag, as Minecraft writes it</td></tr>
 *   <tr><td>{@code a&b}, {@code a|b}, {@code a^b}, {@code !a}, {@code (a|b)&!c}</td><td>and, or, xor, not, group; ! before &amp; before ^ before |</td></tr>
 *   <tr><td>{@code y(65..)}, {@code y(64..128)}</td><td>height</td></tr>
 *   <tr><td>{@code expr(y>64 && x<0)}</td><td>expression over the block's x, y, z</td></tr>
 *   <tr><td>{@code solid()}, {@code touching(stone,1..3)} ...</td><td>functions ({@link MaskFunctions}); () is required</td></tr>
 *   <tr><td>{@code true}, {@code false}</td><td>everything / nothing</td></tr>
 * </table>
 *
 * <p>Parts: logic ({@link #parse}, xor and grouping); one mask ({@code parseToken}: blocks, states, tags, functions,
 * and the refusal of WorldEdit's spellings with the rewrite); height masks; the syntax help.</p>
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

    /** A height written with a comparison sign, only to answer it with the {@code y(...)} it means. */
    private static final Pattern COMPARED_HEIGHT = Pattern.compile("[yY]\\s*(<=?|>=?|==?)\\s*(-?\\d+)(?:\\.\\.(-?\\d+))?");

    /** A block id as the registry spells it, optionally namespaced. */
    private static final Pattern BLOCK_ID = Pattern.compile("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+", Pattern.CASE_INSENSITIVE);
    /** A block with a state: oak_stairs[facing=north,half=top]. */
    private static final Pattern BLOCK_WITH_STATE = Pattern.compile("((?:[a-z0-9_.-]+:)?[a-z0-9_./-]+)\\[([^\\]]*)]", Pattern.CASE_INSENSITIVE);

    private MaskParser() {}

    /**
     * Parses a mask expression string, written as a programming language writes logic: {@code |} is "or", {@code &}
     * is "and", {@code ^} is "xor", {@code !} is "not", {@code ( )} groups, and they bind in that order: ! & ^ |.
     * {@code ,} only separates (block states, bracket arguments), so a {@code ,} or a space between masks is refused
     * with the way to write it (WorldEdit's forms come through {@link WorldEditMasks#convert}).
     *
     * @param expression the mask expression
     * @return the parsed Mask
     * @throws IllegalArgumentException if the expression is invalid
     */
    public static Mask parse(String expression) {
        if (expression == null || expression.trim().isEmpty()) {
            return Mask.ALLOW_ALL;
        }
        String expr = InputDepth.check(expression.trim());
        if (expr.startsWith("=")) throw worldEditForm(expr);   // whole: its && and || are the expression's own
        requireClosed(expr);
        List<String> anyOf = splitTop(expr, '|', true);
        if (anyOf.size() > 1) {
            if (allPlainBlocks(anyOf)) return blockList(String.join(",", anyOf));   // one block mask, not an "or" of many
            List<Mask> masks = new ArrayList<>();
            for (String part : anyOf) masks.add(parse(part));
            return CompositeMask.or(masks.toArray(new Mask[0]));
        }
        List<String> oneOf = splitXor(expr);
        if (oneOf.size() > 1) {
            List<Mask> masks = new ArrayList<>();
            for (String part : oneOf) masks.add(parse(part));
            return CompositeMask.xor(masks.toArray(new Mask[0]));
        }
        List<String> allOf = splitTop(expr, '&', true);
        if (allOf.size() > 1) {
            List<Mask> masks = new ArrayList<>();
            for (String part : allOf) masks.add(parseTerm(part));
            return CompositeMask.and(masks.toArray(new Mask[0]));
        }
        return parseTerm(expr);
    }

    /**
     * Splits on {@code ^} between two masks (xor), outside [] and (). A {@code ^} where a mask starts (the
     * beginning, or after another sign) is left in place, so the term refuses it and shows the {@code [..]} state mask.
     */
    static List<String> splitXor(String s) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        int start = 0;
        char before = 0;   // the last non-space character outside brackets
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            int literalEnd = QuotedLiteral.end(s, i);
            if (literalEnd > i) {
                i = literalEnd - 1;
                continue;
            }
            if (ch == '[' || ch == '(') {
                depth++;
            } else if ((ch == ']' || ch == ')') && depth > 0) {
                depth--;
            } else if (ch == '^' && depth == 0 && before != 0 && "|&^!<>(".indexOf(before) < 0) {
                out.add(s.substring(start, i));
                start = i + 1;
                before = '^';
                continue;
            }
            if (!Character.isWhitespace(ch)) before = ch;
        }
        out.add(s.substring(start));
        return out;
    }

    /** One |/&amp;-free term: a height mask, an expression, a group, or one mask; a "," or a space in it is refused. */
    private static Mask parseTerm(String term) {
        term = term.trim();
        if (term.isEmpty()) {
            throw new InputException("msg.parse.mask.empty_mask_stray", "Empty mask (a stray | or &?)");
        }
        if (term.startsWith("=")) throw worldEditForm(term);
        requireFunctionHeight(term);
        List<String> tokens = new ArrayList<>();
        for (String t : splitTop(term, ' ', false)) {
            if (!t.trim().isEmpty()) tokens.add(t.trim());
        }
        if (tokens.size() > 1) {
            String fixed = String.join("&", tokens);
            throw new InputException("msg.parse.mask.space_not_and",
                "A space does not join masks: write 'and' as '&' - " + fixed, "fixed", fixed);
        }
        String token = tokens.get(0);
        if (splitTop(token, ',', false).size() > 1) {
            String fixed = String.join("|", splitTop(token, ',', false));
            throw new InputException("msg.parse.mask.comma_not_or",
                "',' only separates: write 'or' as '|' - " + fixed, "fixed", fixed);
        }
        return parseToken(token);
    }

    /** Whether every part is a block name or a block with a state (no sign in front). */
    private static boolean allPlainBlocks(List<String> parts) {
        for (String p : parts) {
            String t = p.trim();
            if (t.isEmpty() || !(BLOCK_ID.matcher(t).matches() || BLOCK_WITH_STATE.matcher(t).matches())) return false;
        }
        return true;
    }

    /** Refuses a ( or [ left open, or a ) or ] with nothing to close. */
    private static void requireClosed(String expr) {
        int depth = 0;
        for (int i = 0; i < expr.length(); i++) {
            char ch = expr.charAt(i);
            int literalEnd = QuotedLiteral.end(expr, i);
            if (literalEnd > i) {
                i = literalEnd - 1;
                continue;
            }
            if (ch == '(' || ch == '[') depth++;
            else if (ch == ')' || ch == ']') depth--;
            if (depth < 0) break;
        }
        if (depth != 0) {
            throw new InputException("msg.parse.mask.unbalanced", "Brackets don't match: " + expr, "mask", expr);
        }
    }

    /** One space-free mask. */
    private static Mask parseToken(String token) {
        if (token.isEmpty()) {
            throw new InputException("msg.parse.mask.empty_mask", "Empty mask");
        }
        requireFunctionHeight(token);
        if (UserFunctions.isParameter(token)) return UserFunctions.parameter(token, Mask.class);
        char c = token.charAt(0);
        String rest = token.substring(1).trim();
        if (isWorldEditForm(token)) throw worldEditForm(token);
        switch (c) {
            case '(':   // a group: (stone|dirt), !(stone|dirt)
                if (!token.endsWith(")")) {
                    throw new InputException("msg.parse.mask.unbalanced", "Brackets don't match: " + token, "mask", token);
                }
                return parse(token.substring(1, token.length() - 1));
            case '!':
                return CompositeMask.not(parseToken(rest));

            case '[':   // [facing=north], [waterlogged]: any block with those properties
                return stateMask(token);
            case '#':   // a block tag, as Minecraft writes it: #logs, #minecraft:leaves
                return tagMask(rest, token);
            default: {
                int open = token.indexOf('(');
                if (open > 0 && token.endsWith(")")) {
                    Mask custom = UserFunctions.mask(token.substring(0, open), token.substring(open + 1, token.length() - 1));
                    if (custom != null) return custom;
                    return MaskFunctions.call(token.substring(0, open), token.substring(open + 1, token.length() - 1), token);
                }
                if (token.equalsIgnoreCase("true")) return Mask.ALLOW_ALL;
                if (token.equalsIgnoreCase("false")) return Mask.DENY_ALL;
                return blockList(token);
            }
        }
    }

    /**
     * Whether the mask is one of WorldEdit's or FAWE's spellings (a sign or symbol BuildPali writes as a function, the
     * doubled ## of tags, or a # name that is a function here and not a tag), so it is refused with the rewrite.
     */
    private static boolean isWorldEditForm(String token) {
        char c = token.charAt(0);
        if ("<>%$/{~^=".indexOf(c) >= 0) return true;
        if (c != '#') return false;
        String rest = token.substring(1);
        if (rest.startsWith("#") || rest.contains("[")) return true;
        String name = rest.trim().toLowerCase(Locale.ROOT);
        return WorldEditMasks.isFunctionName(name) && !PlatformBlockInfo.get().tagExists(PlatformBlockInfo.namespaced(name));
    }

    /** The refusal of a WorldEdit spelling, with ours. */
    private static InputException worldEditForm(String text) {
        String fixed = WorldEditMasks.convert(text);
        return new InputException("msg.parse.mask.worldedit_form",
            "That is how WorldEdit writes it; here it is " + fixed, "fixed", fixed);
    }

    /** {@code #logs}: the blocks of that tag. */
    private static Mask tagMask(String tag, String token) {
        if (tag.isEmpty()) throw new InputException("msg.parse.mask.tag_mask_needs_tag_wool", "Tag mask needs a tag: #wool");
        String id = PlatformBlockInfo.namespaced(tag);
        if (!PlatformBlockInfo.get().tagExists(id)) {
            throw new InputException("msg.parse.mask.unknown_block_tag", "Unknown block tag: #" + tag, "tag", tag);
        }
        return new TagMask(id);
    }

    /** {@code [facing=north]} (has it, with that value) or {@code [waterlogged]} (has it), for any block. */
    private static Mask stateMask(String token) {
        if (!token.endsWith("]")) {
            throw new InputException("msg.parse.mask.state_mask_name_value_type_pattern_for_b", "State mask is [name=value,...] — '" + token + "'", "token", token);
        }
        Map<String, String> props = BlockStateMask.parseProperties(token.substring(1, token.length() - 1));
        if (props.isEmpty()) throw new InputException("msg.parse.mask.state_mask_needs_property_facing_north", "State mask needs a property: [facing=north]");
        return new BlockStateMask(null, props);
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
                stated.add(new BlockStateMask(st.group(1), BlockStateMask.parseProperties(st.group(2))));
                continue;
            }
            if (MaskFunctions.isFunction(item) && !PlatformBlockInfo.get().blockExists(PlatformBlockInfo.namespaced(item))) {
                String fixed = item + "()";
                throw new InputException("msg.parse.mask.function_needs_brackets", "A function is called with (): " + fixed,
                    "fixed", fixed);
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

    /** Refuses {@code y>64} and {@code y=64..128}, showing the {@code y(65..)} and {@code y(64..128)} they mean. */
    private static void requireFunctionHeight(String s) {
        Matcher m = COMPARED_HEIGHT.matcher(s);
        if (!m.matches()) return;
        String sign = m.group(1);
        long y = Long.parseLong(m.group(2));
        String range = m.group(3) != null ? y + ".." + m.group(3)
            : sign.equals(">") ? (y + 1) + ".." : sign.equals(">=") ? y + ".."
            : sign.equals("<") ? ".." + (y - 1) : sign.equals("<=") ? ".." + y : String.valueOf(y);
        String fixed = "y(" + range + ")";
        throw new InputException("msg.parse.mask.height_function", "A height is written " + fixed, "fixed", fixed);
    }

    /**
     * Splits on {@code sep} outside [], () and block-entity SNBT {} (whose quoted strings may hold any bracket).
     * With {@code skipDoubled}, "&&" / "||" are left alone — they belong to expression masks.
     */
    public static List<String> splitTop(String s, char sep, boolean skipDoubled) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        int start = 0;
        int braces = 0;
        char quote = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            int literalEnd = (braces == 0 && quote == 0) ? QuotedLiteral.end(s, i) : i;
            if (literalEnd > i) {
                i = literalEnd - 1;
                continue;
            }
            if (quote != 0) {
                if (ch == '\\') i++;
                else if (ch == quote) quote = 0;
            } else if (braces > 0 && (ch == '"' || ch == '\'')) {
                quote = ch;
            } else if (ch == '{') {
                braces++;
            } else if (ch == '}' && braces > 0) {
                braces--;
            } else if (braces > 0) {
                continue;   // inside SNBT nothing splits
            } else if (ch == '[' || ch == '(') {
                depth++;
            } else if ((ch == ']' || ch == ')') && depth > 0) {
                depth--;
            } else if (depth == 0 && (ch == sep || (sep == ' ' && Character.isWhitespace(ch)))) {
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
               "  stone|dirt                 - Those blocks\n" +
               "  oak_stairs[facing=north]   - That block in that state\n" +
               "  [facing=north]             - Any block with that property and value ([waterlogged] = has it)\n" +
               "  #logs                      - Block tag\n" +
               "  regex('minecraft:.*_ore')  - Match the whole namespaced block ID\n" +
               "  a&b  a|b  a^b  !a  (..)    - Both, either, exactly one, not, group\n" +
               "  y(65..)  y(..127)  y(64..128) - Height, both ends included\n" +
               "  expr(y>64 && x<0)          - Expression over x, y, z\n" +
               "  existing() solid() air()   - Not air / stops movement / air\n" +
               "  surface() wall() underground() - Exposed to air / sideways / not at all\n" +
               "  region()                   - Inside the selection\n" +
               "  natural() ores() logs() leaves() liquid() hotbar()\n" +
               "  above(stone) below(stone)  - The block below / above is stone\n" +
               "  offset(0,-1,0,stone)       - The block at that offset is stone\n" +
               "  touching(stone,1..3)       - 1 to 3 of the six neighbours are stone\n" +
               "  around(stone,14..26)       - 14 or more of the 26 cells around are stone\n" +
               "  near(water,3)              - water within 3 blocks\n" +
               "  beside(stone,1..4)         - The same, the four sideways neighbours only\n" +
               "  chance(0.5)  biome(plains) - Random half / that biome\n" +
               "  angle(0..30[,exposed])     - Ground slope in degrees; roc() extrema() too\n" +
               "  surfaceangle(0..45[,size]) - Surface facing within those degrees of up\n" +
               "  noise(simplex,0.4..0.6,size=20) - A band of the noise, 0..1 (perlin, ridged, voronoi too)\n" +
               "  brightness(0..4[,sky])     - Light level\n" +
               "  radius(3..5)               - 3 to 5 blocks from where the edit starts\n" +
               "  axis(x)                    - The layer through where the edit starts\n" +
               "Units: shares are 0..1, angles degrees; percent(50) deg(30) rad(0.5) slope(1) write another\n";
    }
}
