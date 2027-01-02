package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.command.syntax.QuotedLiteral;
import dev.buildpali.core.logic.expression.WorldEditExpressions;
import dev.buildpali.core.logic.materials.NumberIds;

import dev.buildpali.api.msg.InputException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rewrites a mask written the WorldEdit or FAWE way into BuildPali's spelling (Minecraft's notation, logic operators
 * and functions), so their habits keep working through the we_compat aliases while /bp has one spelling per mask.
 * Parts:
 * <ul>
 *   <li>{@link #convert}: spaces become &amp;, comma lists become |, signs ({@code ! > <}) wrap what follows;</li>
 *   <li>one mask: {@code ##tag}, {@code #name}, {@code #name[a][b]} and the {@code ~ ^ % $ /} forms into functions;</li>
 *   <li>the table of WorldEdit's and FAWE's # names.</li>
 * </ul>
 */
public final class WorldEditMasks {
    private WorldEditMasks() {}

    /** WorldEdit's and FAWE's {@code #name} masks without arguments, as BuildPali writes them. */
    private static final Map<String, String> NAMED;
    static {
        Map<String, String> m = new HashMap<>();
        m.put("existing", "notair()");
        for (String n : new String[]{"solid", "fullcube", "air", "surface", "wall", "underground", "natural",
                                     "liquid", "leaves", "hotbar", "clipboard"}) {
            m.put(n, n + "()");
        }
        m.put("exposed", "surface()");
        m.put("copy", "clipboard()");
        for (String n : new String[]{"region", "sel", "selection", "dregion", "dsel", "dselection"}) m.put(n, "region()");
        m.put("ore", "ores()");
        m.put("ores", "ores()");
        m.put("fluids", "liquid()");
        m.put("wood", "logs()");
        m.put("logs", "logs()");
        m.put("xaxis", "axis(x)");
        m.put("yaxis", "axis(y)");
        m.put("zaxis", "axis(z)");
        for (String n : new String[]{"all", "any", "true"}) m.put(n, "true");
        m.put("none", "false");
        m.put("false", "false");
        NAMED = Collections.unmodifiableMap(m);
    }

    /** FAWE's {@code |[mask][min][max]} where a mask starts, before its {@code |} reads as "or". */
    private static final Pattern SIDE_COUNT = Pattern.compile("(^|[\\s,&!<>])\\|\\[");
    /** What is a state, {@code [facing=north]}, and not FAWE's brackets around a mask, {@code ![stone]}. */
    private static final Pattern STATES = Pattern.compile("[a-z0-9_]+=[a-z0-9_-]+(?:,[a-z0-9_]+=[a-z0-9_-]+)*");

    /** Whether {@code #name} (no brackets) is one of WorldEdit's or FAWE's named masks. */
    static boolean isFunctionName(String name) {
        return NAMED.containsKey(name);
    }

    /**
     * WorldEdit's mask as BuildPali writes it: masks joined by spaces become {@code &}, a comma list becomes {@code |}
     * (grouped when it sits next to others), and a sign covers everything after it: {@code !stone,dirt} meant
     * "neither", so it becomes {@code !(stone|dirt)}; {@code >stone,dirt} becomes {@code above(stone|dirt)}.
     * {@code stone,dirt !air} gives {@code (stone|dirt)&!air}. An expression mask ({@code =...}) is left whole.
     */
    public static String convert(String worldEdit) {
        if (worldEdit == null) return null;
        String text = worldEdit.trim();
        if (text.isEmpty()) return text;
        if (text.startsWith("=")) return expression(text);
        text = SIDE_COUNT.matcher(text).replaceAll("$1#beside[");
        text = rewriteIdPatterns(text);
        for (char op : new char[]{'|', '&'}) {   // FAWE also joins with | and &
            List<String> parts = MaskParser.splitTop(text, op, true);
            if (parts.size() > 1) {
                List<String> out = new ArrayList<>();
                for (String p : parts) {
                    String c = convert(p);
                    out.add(op == '&' && MaskParser.splitTop(c, '|', true).size() > 1 ? "(" + c + ")" : c);
                }
                return String.join(String.valueOf(op), out);
            }
        }
        List<String> terms = new ArrayList<>();
        for (String t : MaskParser.splitTop(text, ' ', false)) if (!t.trim().isEmpty()) terms.add(t.trim());
        List<String> out = new ArrayList<>();
        for (String t : terms) {
            String c = term(t);
            out.add(terms.size() > 1 && compound(c) ? "(" + c + ")" : c);
        }
        return String.join("&", out);
    }

    // Translate ID patterns before mask separators consume a regex alternation or a quantifier comma.
    private static String rewriteIdPatterns(String source) {
        StringBuilder out = new StringBuilder();
        int start = 0, depth = 0;
        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);
            int end = QuotedLiteral.end(source, i);
            if (end > i) { i = end - 1; continue; }
            if (c == '\\') { i++; continue; }
            if (c == '(' || c == '[' || c == '{') depth++;
            else if (c == ')' || c == ']' || c == '}') depth--;
            else if (depth == 0 && (c == ',' || c == '&' || Character.isWhitespace(c))) {
                out.append(idPattern(source.substring(start, i))).append(c);
                start = i + 1;
            }
        }
        return out.append(idPattern(source.substring(start))).toString();
    }

    private static final Pattern STATE_SUFFIX = Pattern.compile("(\\[[a-z0-9_]+=[a-z0-9_-]+(?:,[a-z0-9_]+=[a-z0-9_-]+)*\\])$");

    private static String idPattern(String atom) {
        int signs = 0;
        while (signs < atom.length() && "!<>".indexOf(atom.charAt(signs)) >= 0) signs++;
        String body = atom.substring(signs);
        if (body.isEmpty() || "#~%$/={".indexOf(body.charAt(0)) >= 0
                || body.startsWith("^[") || body.startsWith("^=[") || body.startsWith("\\[")) return atom;
        int open = body.indexOf('(');
        if (open > 0 && MaskFunctions.isFunction(body.substring(0, open))) return atom;
        // A mistyped data value such as 0:1.0 must not turn into a regular expression.
        if (body.indexOf(':') >= 0 && Character.isDigit(body.charAt(0))) NumberIds.convertToken(body);
        Matcher states = STATE_SUFFIX.matcher(body);
        String id = states.find() ? body.substring(0, states.start()) : body;
        if (id.isEmpty() || id.matches("[a-zA-Z0-9_:/-]+") || id.startsWith("[")) return atom;
        if (id.startsWith("(") && id.endsWith(")") && (id.contains(",") || id.contains("#"))) return atom;
        // FAWE prefixes the pattern before compiling it (including the capturing group and its precedence).
        String javaRegex = "(minecraft:)?" + id;
        if (id.length() != body.length()) {
            // FAWE uses find() for the ID portion when block properties follow it.
            return atom.substring(0, signs) + "(" + BlockIdRegexMask.format(".*(?:" + javaRegex + ").*")
                    + "&" + states.group(1) + ")";
        }
        return atom.substring(0, signs) + BlockIdRegexMask.format(javaRegex);
    }

    /** {@code =y>64} as {@code expr(y>64)}. */
    private static String expression(String mask) {
        return "expr(" + WorldEditExpressions.convert(mask.substring(1)).trim() + ")";
    }

    /** One space-free WorldEdit term: its signs, then one mask or a comma list of them. */
    private static String term(String t) {
        if (t.startsWith("=")) return expression(t);
        int signs = 0;
        while (signs < t.length() && "!<>".indexOf(t.charAt(signs)) >= 0) signs++;
        String body = t.substring(signs);
        List<String> parts = MaskParser.splitTop(body, ',', false);
        String core;
        if (signs > 0 && bracketed(body) && !STATES.matcher(unbracketed(body)).matches()) {
            core = convert(unbracketed(body));   // ![stone,dirt]
        } else if (parts.size() == 1) {
            core = item(body.trim());
        } else {
            List<String> items = new ArrayList<>();
            for (String p : parts) if (!p.trim().isEmpty()) items.add(term(p.trim()));
            core = String.join("|", items);
        }
        for (int s = signs - 1; s >= 0; s--) {
            char sign = t.charAt(s);
            if (sign == '>') core = "above(" + core + ")";
            else if (sign == '<') core = "below(" + core + ")";
            else core = "!" + (compound(core) ? "(" + core + ")" : core);
        }
        return core;
    }

    /** Whether {@code s} has a top-level operator, so it needs brackets under a sign or next to others. */
    private static boolean compound(String s) {
        return MaskParser.splitTop(s, '|', true).size() > 1 || MaskParser.splitTop(s, '&', true).size() > 1
            || MaskParser.splitXor(s).size() > 1;
    }

    /** Whether all of {@code s} is in one pair of square brackets. */
    private static boolean bracketed(String s) {
        if (!s.startsWith("[") || !s.endsWith("]")) return false;
        int depth = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '[') depth++;
            else if (s.charAt(i) == ']' && --depth == 0) return i == s.length() - 1;
        }
        return false;
    }

    /** {@code s} without the square brackets around all of it. */
    private static String unbracketed(String s) {
        return bracketed(s) ? s.substring(1, s.length() - 1).trim() : s;
    }

    /** One mask without signs or commas: WorldEdit's and FAWE's symbol and # forms become functions. */
    private static String item(String i) {
        if (i.isEmpty()) return i;
        char c = i.charAt(0);
        String rest = i.substring(1);
        switch (c) {
            case '(': return i.endsWith(")") ? "(" + convert(i.substring(1, i.length() - 1)) + ")" : i;
            case '#': return hash(rest);
            case '~': return neighbours("touching", rest);
            case '^': return state(i);
            case '%':
                rest = unbracketed(rest);
                return "chance(percent(" + (rest.endsWith("%") ? rest.substring(0, rest.length() - 1) : rest) + "))";
            case '$': return "biome(" + unbracketed(rest) + ")";
            case '/':
            case '\\': return slope("angle", rest);
            case '{': {
                List<String> a = FaweMaskSyntax.richArgs(rest);
                return a.size() == 2 ? "radius(" + a.get(0) + ".." + a.get(1) + ")" : i;
            }
            default: return numberId(i);
        }
    }

    /** {@code 35:14} as {@code red_wool}; a number alone ({@code 53}) is the block in any state. */
    private static String numberId(String i) {
        String block = NumberIds.convertToken(i);
        if (block == null) return i;
        int states = block.indexOf('[');
        return states < 0 || i.indexOf(':') >= 0 ? block : block.substring(0, states);
    }

    /** After a #: a tag ({@code ##logs}), a named mask ({@code #solid}) or a bracketed FAWE mask ({@code #angle[..]}). */
    private static String hash(String rest) {
        if (rest.startsWith("#")) return "#" + rest.substring(1);
        int open = rest.indexOf('[');
        String name = (open < 0 ? rest : rest.substring(0, open)).trim().toLowerCase(Locale.ROOT);
        String args = open < 0 ? "" : rest.substring(open);
        if (open < 0) return NAMED.containsKey(name) ? NAMED.get(name) : "#" + rest;
        switch (name) {
            case "angle": return slope("angle", args);
            case "roc": return slope("bend", args);
            case "extrema": return extrema(args);
            case "beside": return neighbours("beside", args);
            case "adjacent": return neighbours("touching", args);
            case "surfaceangle": {
                List<String> a = FaweMaskSyntax.richArgs(args);
                if (a.size() < 2) break;
                return "surfaceangle(" + a.get(0) + ".." + a.get(1) + (a.size() > 2 ? "," + a.get(2) : "") + ")";
            }
            case "simplex":
            case "perlin":
            case "rmf":
            case "ridged":
            case "voronoi": {
                List<String> a = FaweMaskSyntax.richArgs(args);
                if (a.size() != 3) break;
                String kind = name.equals("rmf") ? "ridged" : name;
                return "noise(" + kind + ",percent(" + a.get(1) + ".." + a.get(2) + "),size=" + a.get(0) + ")";
            }
            case "noise": {   // BuildPali's old #noise[scale,threshold]: scale was a frequency, so size is 1/scale
                List<String> a = FaweMaskSyntax.richArgs(args);
                if (a.size() != 1) break;
                String[] st = a.get(0).replace(" ", "").split(",");
                try {
                    double size = 1.0 / Double.parseDouble(st[0]);
                    String threshold = st.length > 1 ? st[1] : "0.5";
                    return "noise(perlin," + threshold + "..,size=" + number(size) + ")";
                } catch (NumberFormatException e) {
                    break;
                }
            }
            case "brightness": {
                List<String> a = FaweMaskSyntax.richArgs(args);
                if (a.size() < 2) break;
                return "brightness(" + a.get(0) + ".." + a.get(1) + (a.size() > 2 ? ",sky" : "") + ")";
            }
            case "offset": return offset(args);
            default: break;
        }
        return "#" + rest;
    }

    /** FAWE {@code #offset[x][y][z][mask]}, or BuildPali's old {@code #offset[x,y,z]mask}. */
    private static String offset(String args) {
        int close = args.indexOf(']');
        String first = close > 0 ? args.substring(1, close) : "";
        if (first.contains(",")) {   // [x,y,z]mask
            String mask = args.substring(close + 1).trim();
            return "offset(" + first.replace(" ", "") + "," + (mask.isEmpty() ? "notair()" : convert(mask)) + ")";
        }
        List<String> a = FaweMaskSyntax.richArgs(args);
        if (a.size() != 4) return "#offset" + args;
        return "offset(" + a.get(0) + "," + a.get(1) + "," + a.get(2) + "," + convert(a.get(3)) + ")";
    }

    /** {@code ~[mask][min][max]} or {@code ~mask}: a count of matching neighbours; only a min means exactly that many. */
    private static String neighbours(String fn, String args) {
        List<String> a = args.startsWith("[") ? FaweMaskSyntax.richArgs(args) : Collections.singletonList(args);
        if (a.isEmpty() || a.size() > 3) return fn + "(" + args + ")";
        String range = a.size() == 1 ? "" : "," + (a.size() == 2 ? a.get(1) : a.get(1) + ".." + a.get(2));
        return fn + "(" + convert(a.get(0)) + range + ")";
    }

    /** {@code [min][max][-o]}: a slope range, -o for exposed blocks only. */
    private static String slope(String fn, String args) {
        boolean exposed = false;
        List<String> bounds = new ArrayList<>();
        for (String a : FaweMaskSyntax.richArgs(args)) {
            if (a.equalsIgnoreCase("-o")) exposed = true;
            else bounds.add(a);
        }
        if (bounds.size() != 2) return fn + "(" + args + ")";
        // FAWE reads a bare bound as a slope and 30d as degrees. Our angle() reads degrees (slope() says the other);
        // bend() reads the plain number, so a 30d there becomes its slope
        String lo = bounds.get(0).trim(), hi = bounds.get(1).trim();
        boolean degLo = lo.toLowerCase(Locale.ROOT).endsWith("d"), degHi = hi.toLowerCase(Locale.ROOT).endsWith("d");
        String range;
        if (!fn.equals("angle")) range = plainBound(lo, degLo) + ".." + plainBound(hi, degHi);
        else if (!degLo && !degHi) range = "slope(" + lo + ".." + hi + ")";
        else range = angleBound(lo, degLo) + ".." + angleBound(hi, degHi);
        return fn + "(" + range + (exposed ? ",exposed" : "") + ")";
    }

    /**
     * FAWE's {@code #extrema[min][max]}: the bend where both sides go the same way, below 0 on a peak and above 0 in a
     * pit, strictly between its bounds; 0, where neither holds, is a value like any other.
     */
    private static String extrema(String args) {
        boolean exposed = false;
        List<Double> bounds = new ArrayList<>();
        for (String a : FaweMaskSyntax.richArgs(args)) {
            if (a.equalsIgnoreCase("-o")) {
                exposed = true;
                continue;
            }
            String b = a.trim().toLowerCase(Locale.ROOT);
            try {
                bounds.add(Double.parseDouble(plainBound(b, b.endsWith("d"))));
            } catch (NumberFormatException e) {
                return "#extrema" + args;
            }
        }
        if (bounds.size() != 2) return "#extrema" + args;
        double lo = bounds.get(0), hi = bounds.get(1);
        String only = exposed ? ",exposed" : "";
        if (lo >= 0) return "(" + between("pits", lo, hi, only) + ")";
        if (hi <= 0) return "(" + between("peaks", -hi, -lo, only) + ")";
        return "(bend(-1000..1000" + only + ")&!peaks(" + number(-lo) + "..)&!pits(" + number(hi) + "..))";
    }

    /** {@code fn} strictly between two bounds, which it includes itself. */
    private static String between(String fn, double lo, double hi, String only) {
        return fn + "(0.." + only + ")&!" + fn + "(0.." + number(lo) + ")&!" + fn + "(" + number(hi) + "..)";
    }

    private static String plainBound(String b, boolean degrees) {
        if (!degrees) return b;
        try {
            return number(Math.tan(Math.toRadians(Double.parseDouble(b.substring(0, b.length() - 1)))));
        } catch (NumberFormatException e) {
            return b;
        }
    }

    private static String angleBound(String b, boolean degrees) {
        return degrees ? b.substring(0, b.length() - 1) : "slope(" + b + ")";
    }

    /** A number without a trailing ".0" or float noise. */
    private static String number(double v) {
        String t = new java.math.BigDecimal(v).round(new java.math.MathContext(6)).stripTrailingZeros().toPlainString();
        return t;
    }

    /** WorldEdit's state masks: {@code ^[a=b]} lets a block without the property through, {@code ^=[a=b]} does not. */
    private static String state(String base) {
        boolean strict = base.startsWith("^=[");
        if (!strict && !base.startsWith("^[") || !base.endsWith("]")) return base;
        String body = base.substring(strict ? 3 : 2, base.length() - 1);
        List<String> each = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (String kv : MaskParser.splitTop(body, ',', false)) {
            String p = kv.trim();
            if (p.isEmpty()) continue;
            int eq = p.indexOf('=');
            String name = eq < 0 ? p : p.substring(0, eq).trim();
            names.add("[" + name + "]");
            each.add("([" + p + "]|![" + name + "])");
        }
        if (each.isEmpty()) return base;
        if (strict && each.size() == 1) return "[" + body.trim() + "]";
        String lenient = String.join("&", each);
        String whole = strict ? lenient + "&(" + String.join("|", names) + ")" : lenient;
        return each.size() == 1 && !strict ? whole : "(" + whole + ")";
    }
}
