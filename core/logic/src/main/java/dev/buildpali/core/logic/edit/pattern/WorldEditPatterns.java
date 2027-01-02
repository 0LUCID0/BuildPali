package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.mask.FaweMaskSyntax;
import dev.buildpali.core.logic.edit.mask.MaskFunctions;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.mask.WorldEditMasks;
import dev.buildpali.core.logic.expression.WorldEditExpressions;
import dev.buildpali.core.logic.materials.NumberIds;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

/**
 * Rewrites patterns written in WorldEdit or FAWE syntax ({@code 50%stone}, {@code stone:3},
 * {@code #simplex[10][stone,dirt]}, {@code ##logs}, {@code ^oak_stairs}, {@code $plains}, ...) into
 * BuildPali's canonical native pattern syntax ({@code weight(50,stone)}, {@code noise(...)}, ...).
 *
 * <p>Used both to produce the rewrite hint when {@link PatternParser} refuses legacy syntax and
 * for {@code we_compat} ({@code wepattern}). Stored data is never rewritten on load (one version before release).</p>
 */
public final class WorldEditPatterns {
    private WorldEditPatterns() {}

    /** Bare #name tokens in WorldEdit/FAWE without bracketed arguments. */
    private static final Map<String, String> NAMED_HASH;
    static {
        Map<String, String> m = new HashMap<>();
        m.put("#existing", "same()");
        m.put("#keep", "same()");
        m.put("#hand", "hand()");
        m.put("#hotbar", "hotbar()");
        m.put("#biome", "biomesurface()");
        m.put("#copy", "clipboard()");
        m.put("#clipboard", "clipboard()");
        m.put("#lighten", "lighten()");
        m.put("#darken", "darken()");
        m.put("#anglecolor", "anglecolor()");
        m.put("#anglecolour", "anglecolor()");
        NAMED_HASH = Collections.unmodifiableMap(m);
    }

    private static final java.util.regex.Pattern PERCENT_WEIGHT =
        java.util.regex.Pattern.compile("(\\d+(?:\\.\\d+)?)%(.+)");
    private static final java.util.regex.Pattern CLIPBOARD = java.util.regex.Pattern.compile(
        "#(?:clipboard|copy)@\\[\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*]",
        java.util.regex.Pattern.CASE_INSENSITIVE);
    private static final java.util.regex.Pattern RATIO_NUMBER =
        java.util.regex.Pattern.compile("\\d+(?:\\.\\d+)?");

    private static final java.util.regex.Pattern HELD_WITH_STATE = java.util.regex.Pattern.compile(
        "(hand|offhand|pos1)(\\[[^\\]]+])", java.util.regex.Pattern.CASE_INSENSITIVE);
    private static final java.util.regex.Pattern SLOT = java.util.regex.Pattern.compile(
        "slot(\\d{1,2})(\\[[^\\]]+])?", java.util.regex.Pattern.CASE_INSENSITIVE);
    private static final java.util.regex.Pattern PLAYER_NAME = java.util.regex.Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final java.util.regex.Pattern MOB_ID = java.util.regex.Pattern.compile("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+");
    private static final Set<String> WOOL_COLOURS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple",
        "blue", "brown", "green", "red", "black")));

    /** Whether {@code t} is a block with data behind a {@code |}, WorldEdit's sign text, head owner or spawner mob. */
    static boolean hasBlockData(String t) {
        return !t.startsWith("#") && MaskParser.splitTop(t, '|', false).size() > 1;
    }

    private static String convertBlockData(String t) {
        List<String> parts = MaskParser.splitTop(t, '|', false);
        String block = parts.get(0).trim();
        int state = block.indexOf('[');
        String id = (state < 0 ? block : block.substring(0, state)).toLowerCase(Locale.ROOT);
        String first = parts.get(1).trim();
        if (parts.size() == 2 && first.startsWith("{")) return block + first;
        if (id.endsWith("_sign") && parts.size() <= 5) {
            StringBuilder out = new StringBuilder("sign(").append(block);
            for (String line : parts.subList(1, parts.size())) {
                out.append(",'").append(line.replace("'", "''").replace("$", "$$")).append('\'');
            }
            return out.append(')').toString();
        }
        if ((id.endsWith("player_head") || id.endsWith("player_wall_head")) && parts.size() == 2 && PLAYER_NAME.matcher(first).matches()) {
            return "nbt(" + block + ",'{profile:{name:\"" + first + "\"}}')";
        }
        String mob = first.toLowerCase(Locale.ROOT);
        if (id.endsWith("spawner") && parts.size() == 2 && MOB_ID.matcher(mob).matches()) {
            return "nbt(" + block + ",'{SpawnData:{entity:{id:\"" + (mob.indexOf(':') < 0 ? "minecraft:" + mob : mob) + "\"}}}')";
        }
        return t;
    }

    /** Whether {@code t} is {@code slot5}, {@code =x%16} or a number ID. */
    static boolean isSlotFormulaOrNumber(String t) {
        return t.startsWith("=") || SLOT.matcher(t).matches() || NumberIds.convertToken(t) != null;
    }

    /** Returns {@code true} if {@code token} is a legacy `#name` without arguments. */
    static boolean isLegacyHash(String token) {
        return token != null && NAMED_HASH.containsKey(token.trim().toLowerCase(Locale.ROOT));
    }

    /** Rewrites a WorldEdit/FAWE pattern string into BuildPali's native pattern syntax. */
    public static String convert(String raw) {
        if (raw == null) return "";
        String t = raw.trim();
        if (t.isEmpty()) return "";

        List<String> parts = MaskParser.splitTop(t, ',', false);
        if (parts.size() > 1) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append(convertItem(parts.get(i).trim()));
            }
            return sb.toString();
        }
        return convertItem(t);
    }

    private static String convertItem(String t) {
        if (t.isEmpty()) return "";
        String lower = t.toLowerCase(Locale.ROOT);

        // Wrapped list: (50%stone, dirt)
        if (PatternParser.isWrappedInParens(t)) {
            return "(" + convert(t.substring(1, t.length() - 1)) + ")";
        }

        // Legacy bare function without (): hand -> hand()
        if (isBareFunction(t)) {
            return lower + "()";
        }

        // Named zero-arg hash tokens
        String named = NAMED_HASH.get(lower);
        if (named != null) return named;

        // #clipboard@[x,y,z]
        Matcher clip = CLIPBOARD.matcher(t);
        if (clip.matches()) {
            return "clipboard(" + clip.group(1) + "," + clip.group(2) + "," + clip.group(3) + ")";
        }

        // hand[facing=east]
        Matcher held = HELD_WITH_STATE.matcher(t);
        if (held.matches()) return held.group(1).toLowerCase(Locale.ROOT) + "(" + held.group(2) + ")";

        // slot5, slot5[facing=east]
        Matcher slot = SLOT.matcher(t);
        if (slot.matches()) return "slot(" + slot.group(1) + (slot.group(2) == null ? "" : "," + slot.group(2)) + ")";

        // =x%16: the result is a number ID
        if (t.startsWith("=")) return "expr(" + WorldEditExpressions.convert(t.substring(1)).trim() + ")";

        // 35:14, before the :14 reads as a ratio
        String numbered = NumberIds.convertToken(t);
        if (numbered != null) return numbered;

        // FAWE: a colour's name alone is that wool
        if (WOOL_COLOURS.contains(lower)) return lower + "_wool";

        // ## / ##tag / ##*tag
        if ("##".equals(t)) return "same()";
        if (t.startsWith("##")) {
            String rest = t.substring(2).trim();
            if (rest.startsWith("*")) {
                return "anystate(#" + rest.substring(1).trim() + ")";
            }
            return "#" + rest;
        }

        // ^oak_stairs / ^[facing=north]
        if (t.startsWith("^")) {
            String kept = t.substring(1).trim();
            return "keep(" + (kept.startsWith("##") ? kept.substring(1) : kept) + ")";
        }

        // *oak_log
        if (t.startsWith("*")) {
            return "anystate(" + t.substring(1).trim() + ")";
        }

        // $plains -> biome(plains)
        if (t.startsWith("$")) {
            return "biome(" + t.substring(1).trim() + ")";
        }

        // %<depth>%<pattern> surface layer pattern
        if (t.startsWith("%")) {
            int secondPct = t.indexOf('%', 1);
            if (secondPct > 1) {
                String depthStr = t.substring(1, secondPct).trim();
                String innerStr = t.substring(secondPct + 1).trim();
                if (!innerStr.isEmpty() && isDigits(depthStr)) {
                    return "surfacelayer(" + depthStr + "," + wrapIfList(convert(innerStr)) + ")";
                }
            }
        }

        // 50%stone
        Matcher pct = PERCENT_WEIGHT.matcher(t);
        if (pct.matches()) {
            return "weight(" + pct.group(1) + "," + convertItem(pct.group(2).trim()) + ")";
        }

        // oak_sign|Line 1|Line 2, player_head|name, spawner|pig, chest|{Lock:"a"}
        if (hasBlockData(t)) return convertBlockData(t);

        // stone:3 or oak_stairs[facing=north]:2.5
        String[] ratio = splitTrailingRatio(t);
        if (ratio != null) {
            if ("1".equals(ratio[1]) || "1.0".equals(ratio[1])) {
                return convertItem(ratio[0]);
            }
            return "weight(" + ratio[1] + "," + convertItem(ratio[0]) + ")";
        }

        // Legacy #... patterns
        if (lower.startsWith("#")) {
            return convertHashPattern(t, lower);
        }

        // Native function calls whose inner patterns/masks might contain WE syntax:
        // weight(n,p), gradient(...), noise(...), if(...), etc.
        String[] call = PatternParser.splitCall(t);
        if (call != null) {
            return convertCall(call[0], call[1]);
        }

        return t;
    }

    private static String convertCall(String name, String argsText) {
        String fn = name.toLowerCase(Locale.ROOT);
        if (!PatternFunctions.isFunction(fn)) {
            return name + "(" + argsText + ")";
        }
        List<String> args = MaskParser.splitTop(argsText, ',', false);
        if ("if".equals(fn) && args.size() >= 2) {
            StringBuilder sb = new StringBuilder("if(").append(WorldEditMasks.convert(args.get(0)));
            for (int i = 1; i < args.size(); i++) {
                sb.append(',').append(convert(args.get(i)));
            }
            return sb.append(')').toString();
        }
        if ("weight".equals(fn) && args.size() == 2) {
            return "weight(" + args.get(0).trim() + "," + wrapIfList(convert(args.get(1))) + ")";
        }
        return name + "(" + argsText + ")";
    }

    private static String convertHashPattern(String t, String lower) {
        if (lower.startsWith("#biome[") && t.endsWith("]")) {
            return "biome(" + t.substring("#biome[".length(), t.length() - 1).trim() + ")";
        }
        if (lower.startsWith("#color:")) {
            return "color(" + t.substring("#color:".length()).trim() + ")";
        }
        if (lower.startsWith("#scatter")) {
            return convertScatter(t);
        }
        // #perlin[0.05](stone,dirt) or #perlin(stone,dirt)
        if (lower.startsWith("#perlin") && !lower.matches("#perlin\\[[^\\]]*]\\[.*")) {
            return convertBpPerlin(t);
        }

        int bracket = t.indexOf('[');
        if (bracket < 0) return t;
        List<String> a = FaweMaskSyntax.richArgs(t.substring(bracket));

        if (lower.startsWith("#desaturate[") && a.size() == 1) {
            try {
                double pct = Double.parseDouble(a.get(0).trim());
                double clamped = Math.max(0.0, Math.min(100.0, pct)) / 100.0;
                return "desaturate(" + MaskFunctions.formatNum(clamped) + ")";
            } catch (NumberFormatException ignored) {
                return "desaturate(percent(" + a.get(0).trim() + "))";
            }
        }
        if (starts(lower, "#color[", "#colour[", "#saturate[", "#averagecolor[", "#averagecolour[")) {
            String fn = lower.startsWith("#saturate[") ? "saturate" : lower.startsWith("#colo") ? "color" : "averagecolor";
            if (a.size() == 1) return fn + "(" + a.get(0).trim() + ")";
            if (a.size() >= 3) return fn + "(" + a.get(0).trim() + "," + a.get(1).trim() + "," + a.get(2).trim() + ")";
        }
        if (starts(lower, "#anglecolor[", "#anglecolour[")) {
            return "anglecolor(" + String.join(",", a) + ")";
        }
        if (starts(lower, "#gradient[", "#grad[") && a.size() >= 2) {
            return convertGradient(a);
        }
        if (starts(lower, "#linear2d[", "#l2d[") && !a.isEmpty()) {
            StringBuilder sb = new StringBuilder("cycle2d(").append(convertListArgs(a.get(0)));
            if (a.size() > 1) sb.append(",x=").append(a.get(1).trim());
            if (a.size() > 2) sb.append(",z=").append(a.get(2).trim());
            return sb.append(')').toString();
        }
        if (starts(lower, "#linear3d[", "#l3d[") && !a.isEmpty()) {
            StringBuilder sb = new StringBuilder("cycle3d(").append(convertListArgs(a.get(0)));
            if (a.size() > 1) sb.append(",x=").append(a.get(1).trim());
            if (a.size() > 2) sb.append(",y=").append(a.get(2).trim());
            if (a.size() > 3) sb.append(",z=").append(a.get(3).trim());
            return sb.append(')').toString();
        }
        if (starts(lower, "#linear[", "#l[") && a.size() == 1) {
            return "cycle(" + convertListArgs(a.get(0)) + ")";
        }
        if (lower.startsWith("#mask[") && a.size() >= 2) {
            StringBuilder sb = new StringBuilder("if(")
                .append(WorldEditMasks.convert(a.get(0)))
                .append(',')
                .append(wrapIfList(convert(a.get(1))));
            if (a.size() > 2) sb.append(',').append(wrapIfList(convert(a.get(2))));
            return sb.append(')').toString();
        }
        String axis = starts(lower, "#!x[", "#nx[", "#nox[") ? "x"
            : starts(lower, "#!y[", "#ny[", "#noy[") ? "y"
            : starts(lower, "#!z[", "#nz[", "#noz[") ? "z" : null;
        if (axis != null && a.size() == 1) {
            return "ignore(" + axis + "," + wrapIfList(convert(a.get(0))) + ")";
        }
        if (lower.startsWith("#offset[") && a.size() == 4) {
            return "offset(" + a.get(1).trim() + "," + a.get(2).trim() + "," + a.get(3).trim()
                + "," + wrapIfList(convert(a.get(0))) + ")";
        }
        if (lower.startsWith("#offset[") && a.size() == 2) {   // one number for all three directions
            String by = a.get(1).trim();
            return "offset(" + by + "," + by + "," + by + "," + wrapIfList(convert(a.get(0))) + ")";
        }
        if (starts(lower, "#relative[", "#~[", "#r[", "#rel[") && a.size() == 1) {
            return "relative(" + wrapIfList(convert(a.get(0))) + ")";
        }
        if (starts(lower, "#spread[", "#randomoffset[", "#solidspread[") && (a.size() == 2 || a.size() == 4)) {
            String fn = lower.startsWith("#solidspread[") ? "solidspread"
                : lower.startsWith("#randomoffset[") ? "randomoffset" : "spread";
            if (a.size() == 2) {
                return fn + "(" + a.get(1).trim() + "," + a.get(1).trim() + "," + a.get(1).trim()
                    + "," + wrapIfList(convert(a.get(0))) + ")";
            }
            return fn + "(" + a.get(1).trim() + "," + a.get(2).trim() + "," + a.get(3).trim()
                + "," + wrapIfList(convert(a.get(0))) + ")";
        }
        if (lower.startsWith("#surfacespread[") && a.size() == 2) {
            return "surfacespread(" + a.get(1).trim() + "," + wrapIfList(convert(a.get(0))) + ")";
        }
        if (starts(lower, "#typeswap[", "#ts[", "#swaptype[") && a.size() == 2) {
            return "typeswap(" + a.get(0).trim() + "," + a.get(1).trim() + ")";
        }
        if (starts(lower, "#buffer2d[", "#buffer[") && a.size() == 1) {
            String fn = lower.startsWith("#buffer2d[") ? "once2d" : "once";
            return fn + "(" + wrapIfList(convert(a.get(0))) + ")";
        }
        String noiseKind = lower.startsWith("#simplex[") ? "simplex"
            : lower.startsWith("#rmf[") ? "ridged"
            : lower.startsWith("#voronoi[") ? "voronoi"
            : lower.startsWith("#perlin[") ? "perlin" : null;
        if (noiseKind != null && a.size() == 2) {
            return "noise(" + noiseKind + "," + convertListArgs(a.get(1)) + ",size=" + a.get(0).trim() + ")";
        }
        return t;
    }

    private static String convertGradient(List<String> a) {
        String ax = a.get(0).trim().toLowerCase(Locale.ROOT);
        boolean reversed = ax.startsWith("-");
        String core = reversed ? ax.substring(1).trim() : ax;
        String nativeAxis = ax;
        if (core.startsWith("line:") || core.startsWith("sphere:")) {
            String[] segs = core.split(":");
            if (segs.length == 3) {
                String fn = segs[0];
                String p1 = segs[1].replace(" ", "");
                String p2 = segs[2].replace(" ", "");
                nativeAxis = (reversed ? "-" : "") + fn + "(" + p1 + "," + p2 + ")";
            }
        }
        List<String> rest = new ArrayList<>(a.subList(2, a.size()));
        List<String> named = new ArrayList<>();
        List<String> bounds = new ArrayList<>();
        for (String item : rest) {
            String flag = item.trim().toLowerCase(Locale.ROOT);
            if ("dither".equals(flag) || "d".equals(flag)) named.add("dither=blue");
            else if ("smooth".equals(flag) || "in".equals(flag) || "out".equals(flag)) named.add("curve=" + flag);
            else if ("cut".equals(flag)) named.add("cut=true");
            else bounds.add(item.trim());
        }
        StringBuilder sb = new StringBuilder("gradient(").append(nativeAxis).append(',')
            .append(convertListArgs(a.get(1)));
        if (bounds.size() == 2) {
            sb.append(",from=").append(bounds.get(0)).append(",to=").append(bounds.get(1));
        }
        for (String n : named) {
            sb.append(',').append(n);
        }
        return sb.append(')').toString();
    }

    private static String convertScatter(String t) {
        String density = "0.3";
        String inner = t;
        int start = t.indexOf('[');
        int end = t.indexOf(']');
        if (start > 0 && end > start) {
            density = t.substring(start + 1, end).trim();
            inner = t.substring(end + 1).trim();
        } else {
            inner = t.substring("#scatter".length()).trim();
        }
        if (PatternParser.isWrappedInParens(inner)) {
            inner = inner.substring(1, inner.length() - 1).trim();
        }
        return "scatter(" + density + "," + wrapIfList(convert(inner)) + ")";
    }

    private static String convertBpPerlin(String t) {
        String size = "20";
        String inner = t;
        int start = t.indexOf('[');
        int end = t.indexOf(']');
        if (start > 0 && end > start) {
            String freqStr = t.substring(start + 1, end).trim();
            try {
                double freq = Double.parseDouble(freqStr);
                if (freq > 0) size = MaskFunctions.formatNum(1.0 / freq);
            } catch (NumberFormatException ignored) {}
            inner = t.substring(end + 1).trim();
        } else {
            inner = t.substring("#perlin".length()).trim();
        }
        if (PatternParser.isWrappedInParens(inner)) {
            inner = inner.substring(1, inner.length() - 1).trim();
        }
        return "noise(perlin," + convertListArgs(inner) + ",size=" + size + ")";
    }

    /** Converts a comma-separated list of patterns inside a function argument list, keeping items separate. */
    private static String convertListArgs(String spec) {
        List<String> items = MaskParser.splitTop(spec, ',', false);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            String part = items.get(i).trim();
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(',');
            sb.append(convertItem(part));
        }
        return sb.toString();
    }

    private static String wrapIfList(String converted) {
        return MaskParser.splitTop(converted, ',', false).size() > 1 ? "(" + converted + ")" : converted;
    }

    /**
     * Splits trailing WorldEdit/legacy ratio syntax ({@code stone:3}, {@code oak_stairs[facing=north]:2.5})
     * outside {@code []}, {@code ()}, and {@code {}}. Returns {@code null} for plain namespaced ids.
     */
    static String[] splitTrailingRatio(String part) {
        if (part == null || part.isEmpty()) return null;
        int bracketDepth = 0;
        int parenDepth = 0;
        int braceDepth = 0;
        int lastColon = -1;
        for (int i = 0; i < part.length(); i++) {
            char c = part.charAt(i);
            if (c == '[') bracketDepth++;
            else if (c == ']' && bracketDepth > 0) bracketDepth--;
            else if (c == '(') parenDepth++;
            else if (c == ')' && parenDepth > 0) parenDepth--;
            else if (c == '{') braceDepth++;
            else if (c == '}' && braceDepth > 0) braceDepth--;
            else if (c == ':' && bracketDepth == 0 && parenDepth == 0 && braceDepth == 0) {
                lastColon = i;
            }
        }
        if (lastColon <= 0 || lastColon >= part.length() - 1) return null;
        String base = part.substring(0, lastColon).trim();
        String suffix = part.substring(lastColon + 1).trim();
        if (base.isEmpty() || !RATIO_NUMBER.matcher(suffix).matches()) return null;
        return new String[]{base, suffix};
    }

    private static boolean isBareFunction(String s) {
        return !s.contains("(") && !s.contains("[") && !s.contains("#")
            && PatternFunctions.isFunction(s.trim().toLowerCase(Locale.ROOT));
    }

    private static boolean starts(String lower, String... prefixes) {
        for (String p : prefixes) if (lower.startsWith(p)) return true;
        return false;
    }

    private static boolean isDigits(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }
}
