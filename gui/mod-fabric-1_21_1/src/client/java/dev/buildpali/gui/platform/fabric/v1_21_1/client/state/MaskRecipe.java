package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.core.logic.edit.mask.WorldEditMasks;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A mask put together from conditions instead of typed: groups of conditions, where a block matches when every
 * condition of any one group holds (the mask text's {@code |} between groups, {@code &} inside one, {@code !} for
 * "not"). Written out as the mask text the server reads, and read back from it: a condition it does not know (a
 * deeper bracketed formula, an expression) stays as its text.
 */
public final class MaskRecipe {

    /** What a condition tests. */
    public enum Kind {
        /** The block is one of these (stone dirt), a tag (#logs) or a named mask (solid()). */
        BLOCK,
        /** The block under it is one of these: it stands on top of them. */
        ON_TOP_OF,
        /** The block above it is one of these. */
        UNDER,
        /** Between a and b of its six neighbours are these. */
        TOUCHING,
        /** Between a and b of its four sideways neighbours are these. */
        BESIDE,
        /** Its height is from a to b. */
        HEIGHT,
        /** The ground's slope there is from a to b degrees. */
        ANGLE,
        /** It touches air. */
        SURFACE,
        /** It is inside the selection. */
        IN_SELECTION,
        /** It sees the sky (full sky light). */
        SEES_SKY,
        /** It is in this biome. */
        BIOME,
        /** a percent of blocks, at random. */
        RANDOM,
        /** A condition written as mask text (one the builder has no form for). */
        TEXT
    }

    /** One condition; {@code not} turns it round. */
    public static final class Cond {
        public Kind kind;
        public boolean not;
        public String what;
        public int a, b;

        public Cond(Kind kind) {
            this.kind = kind;
            this.what = defaultWhat(kind);
            this.a = defaultA(kind);
            this.b = defaultB(kind);
        }

        static String defaultWhat(Kind k) {
            switch (k) {
                case BIOME: return "plains";
                case TOUCHING: case BESIDE: return "solid()";
                case TEXT: return "existing()";
                default: return "stone";
            }
        }

        static int defaultA(Kind k) {
            switch (k) {
                case TOUCHING: case BESIDE: return 1;
                case HEIGHT: return 0;
                case ANGLE: return 0;
                case RANDOM: return 50;
                default: return 0;
            }
        }

        static int defaultB(Kind k) {
            switch (k) {
                case TOUCHING: return 6;
                case BESIDE: return 4;
                case HEIGHT: return 64;
                case ANGLE: return 45;
                default: return 0;
            }
        }

        /** Whether the condition reads {@link #what} (a block list, a biome, mask text). */
        public boolean hasWhat() {
            return kind == Kind.BLOCK || kind == Kind.ON_TOP_OF || kind == Kind.UNDER || kind == Kind.TOUCHING
                || kind == Kind.BESIDE || kind == Kind.BIOME || kind == Kind.TEXT;
        }

        /** Whether the condition reads {@link #a} and {@link #b} (a range), or {@link #a} only. */
        public int numbers() {
            switch (kind) {
                case TOUCHING: case BESIDE: case HEIGHT: case ANGLE: return 2;
                case RANDOM: return 1;
                default: return 0;
            }
        }

        /** This condition as mask text (one token, no spaces). */
        public String text() {
            String w = blocks(what);
            String t;
            switch (kind) {
                case BLOCK: t = w.contains("|") ? "(" + w + ")" : w; break;
                case ON_TOP_OF: t = "above(" + w + ")"; break;
                case UNDER: t = "below(" + w + ")"; break;
                case TOUCHING: t = "touching(" + w + "," + Math.min(a, b) + ".." + Math.max(a, b) + ")"; break;
                case BESIDE: t = "beside(" + w + "," + Math.min(a, b) + ".." + Math.max(a, b) + ")"; break;
                case HEIGHT: t = "y=" + Math.min(a, b) + ".." + Math.max(a, b); break;
                case ANGLE: t = "angle(" + Math.min(a, b) + ".." + Math.max(a, b) + ")"; break;
                case SURFACE: t = "surface()"; break;
                case IN_SELECTION: t = "region()"; break;
                case SEES_SKY: t = "brightness(15..15,sky)"; break;
                case BIOME: t = "biome(" + (what == null ? "" : what.trim()) + ")"; break;
                case RANDOM: t = "chance(percent(" + Math.max(1, Math.min(100, a)) + "))"; break;
                default: {
                    String raw = what == null ? "" : what.trim();
                    t = not && compound(raw) ? "(" + raw + ")" : raw;
                    break;
                }
            }
            return (not ? "!" : "") + t;
        }
    }

    /** A typed block list ("stone dirt", "stone,dirt" or "stone|dirt") as the mask's "or" of them. */
    static String blocks(String what) {
        if (what == null) return "";
        List<String> items = new ArrayList<String>();
        for (String part : splitTop(what.trim(), '|')) {
            for (String c : splitTop(part, ',')) {
                for (String s : splitTop(c, ' ')) if (!s.isEmpty()) items.add(s);
            }
        }
        return String.join("|", items);
    }

    /** Whether mask text has a top-level operator, so "not" must take it in brackets. */
    private static boolean compound(String s) {
        return splitTop(s, '|').size() > 1 || splitTop(s, '&').size() > 1 || splitTop(s, '^').size() > 1;
    }

    /** The groups: a block matches when all of any one group's conditions hold. */
    public final List<List<Cond>> groups = new ArrayList<List<Cond>>();

    /** Original legacy mask text when {@link #parse} migrated old WorldEdit/FAWE syntax, else null. */
    public String migratedFrom;

    /** The mask text: groups joined by {@code |}, conditions by {@code &}; empty with no conditions. */
    public String text() {
        StringBuilder sb = new StringBuilder();
        for (List<Cond> g : groups) {
            StringBuilder gs = new StringBuilder();
            for (Cond c : g) {
                String t = c.text();
                if (t.isEmpty() || t.equals("!")) continue;
                if (gs.length() > 0) gs.append(" & ");
                gs.append(t);
            }
            if (gs.length() == 0) continue;
            if (sb.length() > 0) sb.append(" | ");
            sb.append(gs);
        }
        return sb.toString();
    }

    private static final Pattern TOUCHING = Pattern.compile("touching\\((.+),(-?\\d+)\\.\\.(-?\\d+)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern BESIDE = Pattern.compile("beside\\((.+),(-?\\d+)\\.\\.(-?\\d+)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern HEIGHT = Pattern.compile("y=(-?\\d+)\\.\\.(-?\\d+)");
    private static final Pattern ANGLE = Pattern.compile("angle\\((-?\\d+)\\.\\.(-?\\d+)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern RANDOM = Pattern.compile("chance\\(percent\\((\\d+)\\)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CALL = Pattern.compile("(above|below|biome)\\((.+)\\)", Pattern.CASE_INSENSITIVE);

    /** A recipe read from mask text; what it has no form for stays as text conditions. Empty text, no groups. */
    public static MaskRecipe parse(String mask) {
        MaskRecipe r = new MaskRecipe();
        if (mask == null || mask.trim().isEmpty()) return r;
        String m = mask.trim();
        if (m.startsWith("=")) {   // a whole expression keeps its own && and ||: one text condition
            List<Cond> g = new ArrayList<Cond>();
            Cond c = new Cond(Kind.TEXT);
            c.what = m;
            g.add(c);
            r.groups.add(g);
            return r;
        }
        String migrated = WorldEditMasks.migrate(m);
        if (migrated != null && !migrated.equals(m)) {
            r.migratedFrom = m;
            m = migrated;
        }
        for (String part : splitTop(m, '|')) {
            List<Cond> g = new ArrayList<Cond>();
            for (String and : splitTop(part, '&')) {
                if (!and.isEmpty()) g.add(condOf(and));
            }
            if (!g.isEmpty()) r.groups.add(g);
        }
        return r;
    }

    static Cond condOf(String token) {
        boolean not = token.startsWith("!");
        String t = not ? token.substring(1).trim() : token;
        if (not && t.startsWith("(") && t.endsWith(")") && splitTop(t.substring(1, t.length() - 1), '|').size() > 1
            && !simpleList(t.substring(1, t.length() - 1))) {
            t = t.substring(1, t.length() - 1);   // !(a|b): a text condition, turned round
            Cond c = withWhat(Kind.TEXT, t);
            c.not = true;
            return c;
        }
        Cond c = condOfPlain(t);
        c.not = not;
        return c;
    }

    private static Cond condOfPlain(String t) {
        Matcher mm;
        if ((mm = TOUCHING.matcher(t)).matches()) return withRange(Kind.TOUCHING, mm.group(1), mm.group(2), mm.group(3));
        if ((mm = BESIDE.matcher(t)).matches()) return withRange(Kind.BESIDE, mm.group(1), mm.group(2), mm.group(3));
        if ((mm = HEIGHT.matcher(t)).matches()) return withRange(Kind.HEIGHT, null, mm.group(1), mm.group(2));
        if ((mm = ANGLE.matcher(t)).matches()) return withRange(Kind.ANGLE, null, mm.group(1), mm.group(2));
        if ((mm = RANDOM.matcher(t)).matches()) {
            Cond c = new Cond(Kind.RANDOM);
            c.a = Integer.parseInt(mm.group(1));
            return c;
        }
        String low = t.toLowerCase(java.util.Locale.ROOT);
        if (low.equals("surface()")) return new Cond(Kind.SURFACE);
        if (low.equals("region()")) return new Cond(Kind.IN_SELECTION);
        if (low.equals("brightness(15..15,sky)")) return new Cond(Kind.SEES_SKY);
        if ((mm = CALL.matcher(t)).matches()) {
            String fn = mm.group(1).toLowerCase(java.util.Locale.ROOT);
            String inner = mm.group(2);
            if (fn.equals("biome")) return withWhat(Kind.BIOME, inner);
            if (simpleList(inner)) return withWhat(fn.equals("above") ? Kind.ON_TOP_OF : Kind.UNDER, inner.replace('|', ' '));
        }
        String list = t.startsWith("(") && t.endsWith(")") ? t.substring(1, t.length() - 1) : t;
        if (simpleList(list)) return withWhat(Kind.BLOCK, list.replace('|', ' '));
        return withWhat(Kind.TEXT, t);
    }

    /** Blocks, blocks with a state, tags or named masks joined by |: what the block box can show. */
    private static boolean simpleList(String t) {
        return t.matches("#?[a-z0-9_:.\\-]+(\\[[^\\]]*]|\\(\\))?(\\|#?[a-z0-9_:.\\-]+(\\[[^\\]]*]|\\(\\))?)*");
    }

    private static Cond withWhat(Kind k, String what) {
        Cond c = new Cond(k);
        c.what = what;
        return c;
    }

    private static Cond withRange(Kind k, String what, String a, String b) {
        Cond c = new Cond(k);
        if (what != null) c.what = what.replace('|', ' ');
        c.a = Integer.parseInt(a);
        c.b = Integer.parseInt(b);
        return c;
    }

    /** {@code s} split at {@code sep} outside square and round brackets, each part trimmed. */
    static List<String> splitTop(String s, char sep) {
        List<String> out = new ArrayList<String>();
        int depth = 0, start = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '[' || ch == '(') depth++;
            else if (ch == ']' || ch == ')') depth = Math.max(0, depth - 1);
            else if (ch == sep && depth == 0) {
                out.add(s.substring(start, i).trim());
                start = i + 1;
            }
        }
        out.add(s.substring(start).trim());
        return out;
    }
}
