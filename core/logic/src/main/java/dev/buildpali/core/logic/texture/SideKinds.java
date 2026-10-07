package dev.buildpali.core.logic.texture;

/**
 * How a block's four side faces relate, from their pictures (sides given as north, east, south, west, as seen
 * from outside):
 * <ul>
 *   <li>{@link Kind#SAME}: one picture all round (stone, planks, bookshelf);</li>
 *   <li>{@link Kind#TURNED}: one picture turned or mirrored from side to side (glazed terracotta): one colour,
 *       but the edges that meet a neighbour depend on which way the block faces;</li>
 *   <li>{@link Kind#FRONT}: three sides alike and one apart (furnace, dispenser, carved pumpkin): the odd one is
 *       a face that draws the eye, not a surface to build with;</li>
 *   <li>{@link Kind#MIXED}: anything else (crafting table, loom).</li>
 * </ul>
 * Two pictures count as the same when their cells differ by at most {@link #SAME_PICTURE} on average.
 */
public final class SideKinds {

    public enum Kind { SAME, TURNED, FRONT, MIXED }

    /**
     * Mean cell distance (Oklab ×100) up to which two face pictures are the same picture. On the vanilla cubes the
     * same picture (turned or not) measures 0 and the nearest different pair 1.17 (an observer's sides), with
     * nothing between; a quarter of the smallest step the eye sees keeps clear of both.
     */
    public static final double SAME_PICTURE = 0.5;

    private SideKinds() {}

    /** A classification: the kind, the side that stands for the block's sides, and the odd side of a FRONT. */
    public static final class Sides {
        public final Kind kind;
        /** Index (0 north .. 3 west) of the side whose look is shared by the most sides. */
        public final int representative;
        /** For FRONT, the index of the odd side; otherwise -1. */
        public final int front;

        Sides(Kind kind, int representative, int front) {
            this.kind = kind;
            this.representative = representative;
            this.front = front;
        }
    }

    /** Classifies four sides (north, east, south, west); null sides count as unlike everything. */
    public static Sides classify(FaceFeatures[] sides) {
        if (sides == null || sides.length != 4) throw new IllegalArgumentException("four sides");
        boolean[][] same = new boolean[4][4], turned = new boolean[4][4];
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                if (sides[i] == null || sides[j] == null) continue;
                same[i][j] = i == j || distance(sides[i], sides[j], 0) <= SAME_PICTURE;
                turned[i][j] = same[i][j] || bestDistance(sides[i], sides[j]) <= SAME_PICTURE;
            }
        }
        int rep = 0, best = -1;
        for (int i = 0; i < 4; i++) {
            int n = 0;
            for (int j = 0; j < 4; j++) if (turned[i][j]) n++;
            if (n > best) {
                best = n;
                rep = i;
            }
        }
        if (all(same)) return new Sides(Kind.SAME, 0, -1);
        if (all(turned)) return new Sides(Kind.TURNED, 0, -1);
        for (int odd = 0; odd < 4; odd++) {
            boolean othersAlike = true, oddApart = true;
            for (int i = 0; i < 4; i++) {
                if (i == odd) continue;
                if (turned[odd][i]) oddApart = false;
                for (int j = 0; j < 4; j++) if (j != odd && !turned[i][j]) othersAlike = false;
            }
            if (othersAlike && oddApart) return new Sides(Kind.FRONT, (odd + 1) % 4, odd);
        }
        return new Sides(Kind.MIXED, rep, -1);
    }

    private static boolean all(boolean[][] m) {
        for (boolean[] row : m) for (boolean v : row) if (!v) return false;
        return true;
    }

    /** The smallest {@link #distance} over the eight turns and mirrors. */
    public static double bestDistance(FaceFeatures a, FaceFeatures b) {
        double best = Double.POSITIVE_INFINITY;
        for (int t = 0; t < 8; t++) best = Math.min(best, distance(a, b, t));
        return best;
    }

    /**
     * Mean cell distance between {@code a} and {@code b} turned by {@code transform} (0-3: quarter turns, 4-7: the
     * same mirrored), over cells covered in both; infinite when none are.
     */
    public static double distance(FaceFeatures a, FaceFeatures b, int transform) {
        final int n = TextureFeatures.GRID;
        double sum = 0;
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
                double dl = p[0] - q[0], da = p[1] - q[1], db = p[2] - q[2];
                sum += Math.sqrt(dl * dl + da * da + db * db);
                k++;
            }
        }
        return k == 0 ? Double.POSITIVE_INFINITY : sum / k;
    }
}
