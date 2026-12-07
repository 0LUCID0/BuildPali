package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.msg.InputException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
        for (String n : new String[]{"existing", "solid", "air", "surface", "wall", "underground", "natural",
                                     "liquid", "leaves", "hotbar"}) {
            m.put(n, n + "()");
        }
        m.put("exposed", "surface()");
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

    /** Whether {@code #name} (no brackets) is one of WorldEdit's or FAWE's named masks. */
    static boolean isFunctionName(String name) {
        return NAMED.containsKey(name);
    }

    /**
     * Migrates a mask from a structured saved store (preset pack, saved brush, GUI recipe) when it uses legacy
     * WorldEdit/FAWE syntax or missing function brackets, leaving valid native masks and broken non-legacy masks
     * unchanged.
     */
    public static String migrate(String mask) {
        if (mask == null) return null;
        String trimmed = mask.trim();
        if (trimmed.isEmpty()) return mask;
        try {
            MaskParser.parse(trimmed);
            return mask;
        } catch (InputException e) {
            String key = e.getKey();
            if (!"msg.parse.mask.worldedit_form".equals(key)
                    && !"msg.parse.mask.space_not_and".equals(key)
                    && !"msg.parse.mask.comma_not_or".equals(key)
                    && !"msg.parse.mask.function_needs_brackets".equals(key)) {
                return mask;
            }
            String converted = convert(trimmed);
            if (converted.equals(trimmed) && "msg.parse.mask.function_needs_brackets".equals(key)) {
                converted = trimmed + "()";
            }
            if (converted.equals(trimmed)) return mask;
            try {
                MaskParser.parse(converted);
                return converted;
            } catch (InputException check) {
                String ck = check.getKey();
                if ("msg.parse.mask.unknown_block_tag".equals(ck)
                        || "msg.parse.mask.unknown_biome".equals(ck)
                        || "msg.parse.mask.unknown_block_mask".equals(ck)) {
                    return converted;
                }
                return mask;
            } catch (Exception ignored) {
                return mask;
            }
        } catch (Exception ignored) {
            return mask;
        }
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
        if (text.isEmpty() || text.startsWith("=")) return text;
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

    /** One space-free WorldEdit term: its signs, then one mask or a comma list of them. */
    private static String term(String t) {
        if (t.startsWith("=")) return t;
        int signs = 0;
        while (signs < t.length() && "!<>".indexOf(t.charAt(signs)) >= 0) signs++;
        String body = t.substring(signs);
        List<String> parts = MaskParser.splitTop(body, ',', false);
        String core;
        if (parts.size() == 1) {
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
            case '%': return "chance(percent(" + (rest.endsWith("%") ? rest.substring(0, rest.length() - 1) : rest) + "))";
            case '$': return "biome(" + rest + ")";
            case '/': return slope("angle", rest);
            case '{': {
                List<String> a = FaweMaskSyntax.richArgs(rest);
                return a.size() == 2 ? "radius(" + a.get(0) + ".." + a.get(1) + ")" : i;
            }
            default: return i;
        }
    }

    /** After a #: a tag ({@code ##logs}), a named mask ({@code #solid}) or a bracketed FAWE mask ({@code #angle[..]}). */
    private static String hash(String rest) {
        if (rest.startsWith("#")) return "#" + rest.substring(1);
        int open = rest.indexOf('[');
        String name = (open < 0 ? rest : rest.substring(0, open)).trim().toLowerCase(Locale.ROOT);
        String args = open < 0 ? "" : rest.substring(open);
        if (open < 0) return NAMED.containsKey(name) ? NAMED.get(name) : "#" + rest;
        switch (name) {
            case "angle": case "roc": case "extrema": return slope(name, args);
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
            return "offset(" + first.replace(" ", "") + "," + (mask.isEmpty() ? "existing()" : convert(mask)) + ")";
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
        // roc() and extrema() read the plain number, so a 30d there becomes its slope
        String lo = bounds.get(0).trim(), hi = bounds.get(1).trim();
        boolean degLo = lo.toLowerCase(Locale.ROOT).endsWith("d"), degHi = hi.toLowerCase(Locale.ROOT).endsWith("d");
        String range;
        if (!fn.equals("angle")) range = plainBound(lo, degLo) + ".." + plainBound(hi, degHi);
        else if (!degLo && !degHi) range = "slope(" + lo + ".." + hi + ")";
        else range = angleBound(lo, degLo) + ".." + angleBound(hi, degHi);
        return fn + "(" + range + (exposed ? ",exposed" : "") + ")";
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
