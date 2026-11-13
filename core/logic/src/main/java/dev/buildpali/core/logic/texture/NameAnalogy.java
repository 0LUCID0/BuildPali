package dev.buildpali.core.logic.texture;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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
     * The least median design likeness ({@link #design}) a name family needs for its names to be trusted: measured by
     * the harness's palette.name_analogy in the default pack and a 32px pack, glazed terracotta (a different design in
     * each colour) has a median 0.08-0.09 and at most 0.30, the lowest same-kind family (log tops, the end grain of
     * each wood) 0.44, concrete, terracotta, wool and planks 0.97 and up.
     */
    public static final double FAMILY_DESIGN = 0.25;
    /**
     * A face showing less than this share of its picture (a fence post's top, a button) says too little about the
     * surface to judge it: the name decides.
     */
    public static final double JUDGE_OPEN = 0.5;

    private NameAnalogy() {}

    /**
     * Whether the source's name family keeps one design: the same words in a name don't promise the same picture (each
     * glazed terracotta has its own design), so the names are trusted only when the family's median design likeness
     * ({@link #familyDesign}) is at least {@link #FAMILY_DESIGN}. A family that can't be judged (NaN: flat faces) and a
     * source face too open to judge ({@link #JUDGE_OPEN}, a fence post's top) leave it to the name.
     */
    public static boolean trusted(double familyDesign, double sourceOpen) {
        return sourceOpen >= JUDGE_OPEN || Double.isNaN(familyDesign) || familyDesign >= FAMILY_DESIGN;
    }

    /**
     * The median design likeness of {@code source} to the other members of its name family (null ones skipped), or NaN
     * when none can be judged.
     */
    public static double familyDesign(FaceFeatures source, List<FaceFeatures> members) {
        List<Double> ds = new ArrayList<Double>();
        for (FaceFeatures m : members) {
            if (m == null || m == source) continue;
            double d = design(source, m);
            if (!Double.isNaN(d)) ds.add(d);
        }
        if (ds.isEmpty()) return Double.NaN;
        Collections.sort(ds);
        int k = ds.size();
        return k % 2 == 1 ? ds.get(k / 2) : (ds.get(k / 2 - 1) + ds.get(k / 2)) / 2;
    }

    /**
     * The words that can stand where the anchor's changed words stand: every W for which the anchor's name with
     * {@code change[0]} put as W is among {@code names} (red to blue concrete: the 16 colours of "W_concrete").
     */
    public static List<String> alternatives(String anchor, String[] change, Iterable<String> names) {
        List<String> out = new ArrayList<String>();
        if (anchor == null || change == null) return out;
        String[] a = anchor.split("_"), from = change[0].split("_");
        int at = -1;
        for (int i = 0; i + from.length <= a.length && at < 0; i++) {
            boolean match = true;
            for (int j = 0; j < from.length && match; j++) match = a[i + j].equals(from[j]);
            if (match) at = i;
        }
        if (at < 0) return out;
        String prefix = join(a, 0, at), suffix = join(a, at + from.length, a.length);
        String pre = prefix.isEmpty() ? "" : prefix + "_", suf = suffix.isEmpty() ? "" : "_" + suffix;
        for (String n : names) {
            if (n.length() <= pre.length() + suf.length() || !n.startsWith(pre) || !n.endsWith(suf)) continue;
            out.add(n.substring(pre.length(), n.length() - suf.length()));
        }
        return out;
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

    /** Under this spread of lightness across the cells (Oklab ×100) a face has no design to compare: a flat colour. */
    public static final double FLAT_SPREAD = 0.5;

    /**
     * How alike two faces' designs are, whatever their colours: the correlation of the cells' lightness, the best of the
     * 8 turns and mirrors (a design laid turned is the same design), over cells covered in both. 1 for the same design
     * recoloured, near 0 for unrelated ones. NaN when either face is flat (no design to tell).
     */
    public static double design(FaceFeatures a, FaceFeatures b) {
        if (spread(a) < FLAT_SPREAD || spread(b) < FLAT_SPREAD) return Double.NaN;
        double best = -1;
        for (int t = 0; t < 8; t++) best = Math.max(best, correlation(a, b, t));
        return best;
    }

    /** Standard deviation of the covered cells' lightness. */
    static double spread(FaceFeatures f) {
        final int n = TextureFeatures.GRID;
        double s = 0, s2 = 0;
        int k = 0;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float[] c = f.cell(x, y);
                if (c == null) continue;
                s += c[0];
                s2 += c[0] * c[0];
                k++;
            }
        }
        if (k == 0) return 0;
        double m = s / k;
        return Math.sqrt(Math.max(0, s2 / k - m * m));
    }

    /** Pearson correlation of lightness between {@code a} and {@code b} turned by {@code transform} (as {@link SideKinds#distance}). */
    static double correlation(FaceFeatures a, FaceFeatures b, int transform) {
        final int n = TextureFeatures.GRID;
        double sa = 0, sb = 0, saa = 0, sbb = 0, sab = 0;
        int k = 0;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float[] p = a.cell(x, y);
                if (p == null) continue;
                int bx = x, by = y;
                if (transform >= 4) bx = n - 1 - bx;
                for (int r = 0; r < (transform & 3); r++) {
                    int t = bx;
                    bx = n - 1 - by;
                    by = t;
                }
                float[] q = b.cell(bx, by);
                if (q == null) continue;
                sa += p[0];
                sb += q[0];
                saa += p[0] * p[0];
                sbb += q[0] * q[0];
                sab += p[0] * q[0];
                k++;
            }
        }
        if (k < 2) return 0;
        double va = saa - sa * sa / k, vb = sbb - sb * sb / k;
        if (va <= 1e-9 || vb <= 1e-9) return 0;
        return (sab - sa * sb / k) / Math.sqrt(va * vb);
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
