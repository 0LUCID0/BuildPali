package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.core.logic.edit.mask.MaskParser;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Codec between simple block-chip masks ({@code stone,dirt} or {@code !stone,dirt})
 * and full BuildPali mask syntax (spec §0). Expressions using filters, tags, combinators,
 * or block-state brackets report {@code simple = false} for Advanced editing.
 */
public final class BasicMaskChipCodec {

    private static final Pattern PLAIN_BLOCK = Pattern.compile("^[a-z0-9_]+(?::[a-z0-9_]+)?$");

    public record Parsed(boolean simple, boolean exclude, List<String> blocks, String raw) {}

    private BasicMaskChipCodec() {}

    public static Parsed parse(String expr) {
        String raw = expr == null ? "" : expr.trim();
        if (raw.isEmpty()) {
            return new Parsed(true, false, List.of(), "");
        }
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (Character.isWhitespace(c)
                    || c == '|' || c == '&' || c == '#' || c == '$'
                    || c == '>' || c == '<' || c == '[' || c == ']'
                    || c == '~' || c == '=' || c == '(' || c == ')' || c == '%') {
                return new Parsed(false, false, List.of(), raw);
            }
        }
        String[] parts = raw.split(",", -1);
        int negCount = 0;
        for (String p : parts) {
            if (p.isEmpty()) return new Parsed(false, false, List.of(), raw);
            if (p.startsWith("!")) negCount++;
        }
        boolean exclude;
        if (negCount == 0) {
            exclude = false;
        } else if (negCount == parts.length || (parts.length > 1 && negCount == 1 && parts[0].startsWith("!"))) {
            exclude = true;
        } else {
            return new Parsed(false, false, List.of(), raw);
        }

        Set<String> blocks = new LinkedHashSet<>();
        for (String p : parts) {
            String tok = p.startsWith("!") ? p.substring(1) : p;
            String norm = normalizeBlockId(tok);
            if (norm == null) {
                return new Parsed(false, false, List.of(), raw);
            }
            blocks.add(norm);
        }
        return new Parsed(true, exclude, List.copyOf(blocks), raw);
    }

    public static String encode(boolean exclude, List<String> blocks) {
        if (blocks == null || blocks.isEmpty()) return "";
        List<String> clean = new ArrayList<>();
        for (String b : blocks) {
            String norm = normalizeBlockId(b);
            if (norm != null && !clean.contains(norm)) {
                clean.add(norm);
            }
        }
        if (clean.isEmpty()) return "";
        String joined = String.join(",", clean);
        return exclude ? "!" + joined : joined;
    }

    public static String primaryBlockFromMaterial(String materialExpr) {
        if (materialExpr == null || materialExpr.isBlank()) return null;
        String firstSeg = MaskParser.splitTop(materialExpr, ',', false).get(0).trim();
        while (firstSeg.startsWith("(") && firstSeg.endsWith(")") && firstSeg.length() >= 2) {
            firstSeg = MaskParser.splitTop(firstSeg.substring(1, firstSeg.length() - 1), ',', false).get(0).trim();
        }
        firstSeg = unweighted(firstSeg);
        int br = firstSeg.indexOf('[');
        if (br >= 0) {
            firstSeg = firstSeg.substring(0, br).trim();
        }
        if (firstSeg.contains("(")) return null;
        return normalizeBlockId(firstSeg);
    }

    public static String addBlock(Parsed cur, String blockId) {
        String norm = normalizeBlockId(blockId);
        if (norm == null) return cur != null ? cur.raw() : "";
        boolean ex = cur != null && cur.exclude();
        List<String> next = new ArrayList<>(cur != null ? cur.blocks() : List.of());
        if (!next.contains(norm)) next.add(norm);
        return encode(ex, next);
    }

    public static String removeBlock(Parsed cur, String blockId) {
        if (cur == null) return "";
        String norm = normalizeBlockId(blockId);
        List<String> next = new ArrayList<>(cur.blocks());
        if (norm != null) next.remove(norm);
        return encode(cur.exclude(), next);
    }

    public static String toggleExclude(Parsed cur) {
        if (cur == null) return "";
        return encode(!cur.exclude(), cur.blocks());
    }

    private static String normalizeBlockId(String raw) {
        if (raw == null) return null;
        String t = raw.trim().toLowerCase(Locale.ROOT);
        if (t.isEmpty() || !PLAIN_BLOCK.matcher(t).matches()) return null;
        return t.startsWith("minecraft:") ? t.substring("minecraft:".length()) : t;
    }

    /** What an entry of a pattern list places, without its share: {@code weight(3,stone)} is {@code stone}. */
    public static String unweighted(String entry) {
        String e = entry.trim();
        if (!e.toLowerCase(Locale.ROOT).startsWith("weight(") || !e.endsWith(")")) return e;
        List<String> args = MaskParser.splitTop(e.substring("weight(".length(), e.length() - 1), ',', false);
        return args.size() == 2 ? args.get(1).trim() : e;
    }
}
