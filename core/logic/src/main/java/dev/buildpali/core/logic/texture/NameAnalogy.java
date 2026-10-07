package dev.buildpali.core.logic.texture;

/**
 * The palette replace's name analogy: when the anchor changes within its family — the same name but one run of words
 * ({@code red_concrete} to {@code blue_concrete}: {@code red} to {@code blue}; {@code oak_planks} to
 * {@code spruce_planks}) — the same words are changed in another block's name ({@code red_terracotta} to
 * {@code blue_terracotta}, {@code oak_stairs} to {@code spruce_stairs}). Words are the parts between underscores, and
 * only whole words are matched, so red to blue leaves {@code redstone_block} and {@code red_sandstone}'s other words
 * alone. When the anchor changes family ({@code red_concrete} to {@code blue_wool}, {@code oak_planks} to
 * {@code stone_bricks}) nothing is left in common and there is no analogy: the caller falls back to colour.
 */
public final class NameAnalogy {

    /**
     * How much further (in {@link TextureSimilarity.Mode#TEXTURE} distance) the analog's surface may stand from the
     * source's than the target's stands from the anchor's: set by the harness's palette.name_analogy (same-design
     * families pass; at 1.5 the twelve closest glazed terracotta pairs, a different design in each colour, slipped
     * through, at 0 none does).
     */
    public static final double SURFACE_MARGIN = 0;
    /**
     * A face showing less than this share of its picture (a fence post's top, a button) says too little about the
     * surface to judge it: the name decides.
     */
    public static final double JUDGE_OPEN = 0.5;

    private NameAnalogy() {}

    /**
     * Whether a name analog keeps the source's surface as well as the anchor's change kept the anchor's: the same
     * words in a name don't promise the same picture (each glazed terracotta has its own design), so the analog is
     * taken only when its surface is no further from the source's than the target's is from the anchor's, plus
     * {@link #SURFACE_MARGIN}.
     */
    public static boolean trusted(double sourceToAnalog, double anchorToTarget) {
        return sourceToAnalog <= anchorToTarget + SURFACE_MARGIN;
    }

    /** {@link #trusted(double, double)}, or true when the source's face is too open to judge ({@link #JUDGE_OPEN}). */
    public static boolean trusted(double sourceToAnalog, double anchorToTarget, double sourceOpen) {
        return sourceOpen >= JUDGE_OPEN || trusted(sourceToAnalog, anchorToTarget);
    }

    /** {from, to}: the words that differ between the anchor's and the target's names (paths), or null when none can be said. */
    public static String[] change(String anchor, String target) {
        if (anchor == null || target == null || anchor.equals(target)) return null;
        String[] a = anchor.split("_"), t = target.split("_");
        int pre = 0;
        while (pre < a.length && pre < t.length && a[pre].equals(t[pre])) pre++;
        int suf = 0;
        // the common end leaves at least one of the anchor's words to swap (oak_planks to dark_oak_planks: oak to dark_oak)
        while (suf < a.length - pre - 1 && suf < t.length - pre && a[a.length - 1 - suf].equals(t[t.length - 1 - suf])) suf++;
        if (pre + suf == 0) return null;                         // nothing in common: a change of family
        String from = join(a, pre, a.length - suf), to = join(t, pre, t.length - suf);
        if (from.isEmpty() || to.isEmpty()) return null;          // a word added or dropped, not swapped
        return new String[]{from, to};
    }

    /**
     * {@code source}'s name with the words {@code change[0]} swapped for {@code change[1]} (whole words, the first place
     * they stand), or null when they aren't in it.
     */
    public static String apply(String source, String[] change) {
        if (source == null || change == null) return null;
        String[] s = source.split("_"), from = change[0].split("_");
        for (int i = 0; i + from.length <= s.length; i++) {
            boolean match = true;
            for (int j = 0; j < from.length && match; j++) match = s[i + j].equals(from[j]);
            if (!match) continue;
            String before = join(s, 0, i), after = join(s, i + from.length, s.length);
            StringBuilder out = new StringBuilder(before);
            if (out.length() > 0) out.append('_');
            out.append(change[1]);
            if (!after.isEmpty()) out.append('_').append(after);
            return out.toString();
        }
        return null;
    }

    private static String join(String[] w, int from, int to) {
        StringBuilder b = new StringBuilder();
        for (int i = from; i < to; i++) {
            if (b.length() > 0) b.append('_');
            b.append(w[i]);
        }
        return b.toString();
    }
}
