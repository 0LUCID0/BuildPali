package dev.buildpali.core.logic.command.alias;

import dev.buildpali.core.logic.edit.mask.WorldEditMasks;
import dev.buildpali.core.logic.edit.pattern.WorldEditPatterns;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * What follows a WorldEdit or FAWE command name whose words differ from ours, rewritten for the {@code /bp} command.
 * Each method serves one alias type ({@link #TYPES}); words that are the same in both pass as they are.
 */
final class WorldEditLines {

    private WorldEditLines() {}

    /** The alias types that take the rest of the line: {@code webrush} after {@code /brush}, {@code wetool} after {@code /tool}, and so on. */
    static final Set<String> TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "webrush", "wetool", "wesel", "weexpand", "wecopy", "wecut", "wepaste", "wecurve")));

    static String convert(String type, String line) {
        if (line.trim().isEmpty()) return line;
        List<String> words = AliasArgs.split(line);
        switch (type) {
            case "webrush": return brush(words);
            case "wetool": return tool(words);
            case "wesel": return selector(words);
            case "weexpand": return words.get(0).equalsIgnoreCase("vert") ? join("max vertical", words, 1) : line;
            case "wecopy": return join("", masked(words, ""), 0);
            case "wecut": return join("", leftBehind(masked(words, "")), 0);
            case "wepaste": return join("", pasteFlags(masked(words, "ev")), 0);
            case "wecurve": return curve(words);
            default: throw new IllegalArgumentException(type);
        }
    }

    // ---- /brush ----

    private static final Map<String, String> BRUSHES = names(
        "butcher", "removemobs", "kill", "removemobs", "dilate", "fillgaps", "populateschematic", "scatterclipboard",
        "s", "sphere", "c", "cylinder", "cyl", "cylinder", "grav", "gravity", "ex", "extinguish", "copy", "clipboard",
        "splat", "splatter");

    /** Our brushes whose first word is a pattern, and how many patterns they take. */
    private static final Map<String, Integer> PATTERNS = new HashMap<>();
    static {
        for (String b : new String[]{"catenary", "circle", "cylinder", "fill", "layer", "line", "paint", "recursive", "scatter", "set",
                                     "shatter", "sphere", "spline", "stencil", "surface", "surfacespline"}) PATTERNS.put(b, 1);
        PATTERNS.put("gradient", 2);
        PATTERNS.put("texture", 2);
    }

    /** {@code s -h 35:14 5} as {@code sphere red_wool 5 -h}; {@code splatter} as a scatter over every cell, fading from the middle. */
    private static String brush(List<String> words) {
        String typed = words.get(0).toLowerCase(Locale.ROOT), name = BRUSHES.getOrDefault(typed, typed);
        List<String> rest = new ArrayList<>(words.subList(1, words.size()));
        if (name.equals("splatter")) return splatter(rest);
        int patterns = PATTERNS.getOrDefault(name, 0);
        if (patterns == 0) return join(name, rest, 0);
        flagsLast(rest);
        for (int i = 0; i < patterns && i < rest.size(); i++) pattern(rest, i);
        return join(name, rest, 0);
    }

    /** {@code splatter <pattern> <radius> [density, 0.5] ...}. */
    private static String splatter(List<String> words) {
        if (!words.isEmpty()) pattern(words, 0);
        if (words.size() < 2) return join("scatter", words, 0);   // still being typed: the command says what is missing
        boolean density = words.size() > 2 && words.get(2).indexOf('=') < 0;
        if (!density) words.add(2, "0.5");
        words.add(3, "cells=all");
        words.add(4, "edge=" + words.get(1));
        return join("scatter", words, 0);
    }

    // ---- /tool ----

    private static final Map<String, String> TOOLS = names(
        "repl", "replace", "farwand", "selection", "selwand", "selection", "floodfill", "flood", "deltree", "deletetree",
        "info", "blockinfo", "lrbuild", "longrangebuild", "featureplacer", "feature", "structureplacer", "structure");

    /** {@code repl 35:14} as {@code bind replace red_wool}. */
    private static String tool(List<String> words) {
        String typed = words.get(0).toLowerCase(Locale.ROOT), name = TOOLS.getOrDefault(typed, typed);
        if (name.equals("none") || name.equals("unbind")) return join("unbind", words, 1);
        int patterns = name.equals("replace") || name.equals("flood") ? 1 : name.equals("longrangebuild") ? 2 : 0;
        for (int i = 1; i <= patterns && i < words.size(); i++) pattern(words, i);
        if (name.equals("stacker") && words.size() > 2) {
            words.set(2, WorldEditMasks.convert(String.join(" ", words.subList(2, words.size()))));
            words.subList(3, words.size()).clear();
        }
        return join("bind " + name, words, 1);
    }

    // ---- //sel ----

    private static final Map<String, String> SELECTORS = names(
        "cuboid", "wand mode cuboid", "sphere", "wand mode sphere", "cyl", "wand mode cylinder", "cylinder", "wand mode cylinder",
        "ellipsoid", "wand mode ellipsoid", "poly", "lasso", "polygonal", "lasso", "convex", "lasso3d", "hull", "lasso3d",
        "polyhedral", "lasso3d", "polyhedron", "lasso3d", "fuzzy", "connected", "magic", "connected");

    private static String selector(List<String> words) {
        String typed = words.get(0).toLowerCase(Locale.ROOT);
        return join(SELECTORS.getOrDefault(typed, typed.equals("clear") ? typed : "wand mode " + typed), words, 1);
    }

    // ---- //copy, //cut, //paste, //curve ----

    /** {@code -bm <mask>} as {@code -b mask=<mask>}; the flag letters in {@code without} are left out, as we always do what they ask. */
    private static List<String> masked(List<String> words, String without) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < words.size(); i++) {
            String w = words.get(i);
            if (!isFlags(w)) {
                out.add(w);
                continue;
            }
            StringBuilder letters = new StringBuilder();
            boolean mask = false;
            for (char c : w.substring(1).toCharArray()) {
                if (c == 'm') mask = true;
                else if (without.indexOf(c) < 0) letters.append(c);
            }
            if (letters.length() > 0) out.add("-" + letters);
            if (mask) out.add(i + 1 < words.size() ? "mask=" + WorldEditMasks.convert(words.get(++i)) : "-m");
        }
        return out;
    }

    /** cut's loose word is the pattern it leaves behind. */
    private static List<String> leftBehind(List<String> words) {
        for (int i = 0; i < words.size(); i++) {
            String w = words.get(i);
            if (isFlags(w) || w.matches("[a-z]+=.*")) continue;
            words.set(i, "fill=" + WorldEditPatterns.convert(w));
        }
        return words;
    }

    /** paste's {@code -n} moves the selection only. */
    private static List<String> pasteFlags(List<String> words) {
        for (int i = 0; i < words.size(); i++) {
            String w = words.get(i);
            if (!isFlags(w) || w.indexOf('n') < 0) continue;
            String others = w.replace("n", "");
            words.set(i, "selectonly=true");
            if (others.length() > 1) words.add(i, others);
            break;
        }
        return words;
    }

    /** {@code -h stone 2} as {@code stone 0.5 2 -h}: 0.5 is the tension both start from. */
    private static String curve(List<String> words) {
        flagsLast(words);
        pattern(words, 0);
        if (words.size() > 1 && !isFlags(words.get(1))) words.add(1, "0.5");
        return join("", words, 0);
    }

    // ---- words ----

    private static boolean isFlags(String word) {
        return word.length() > 1 && word.charAt(0) == '-' && word.substring(1).chars().allMatch(c -> c >= 'a' && c <= 'z');
    }

    /** WorldEdit writes flags first, ours come after the other words. */
    private static void flagsLast(List<String> words) {
        for (int n = words.size(); n > 0 && isFlags(words.get(0)); n--) words.add(words.remove(0));
    }

    private static void pattern(List<String> words, int i) {
        if (i < words.size() && !isFlags(words.get(i))) words.set(i, WorldEditPatterns.convert(words.get(i)));
    }

    private static String join(String start, List<String> words, int from) {
        StringBuilder sb = new StringBuilder(start);
        for (String w : words.subList(from, words.size())) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(AliasArgs.requote(w));
        }
        return sb.toString();
    }

    private static Map<String, String> names(String... pairs) {
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put(pairs[i], pairs[i + 1]);
        return Collections.unmodifiableMap(m);
    }
}
