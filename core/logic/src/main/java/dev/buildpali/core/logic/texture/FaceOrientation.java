package dev.buildpali.core.logic.texture;

import java.util.List;

/**
 * Which way each rung of a ladder should face, when a rung can be placed turned (glazed terracotta's picture turns with
 * its facing): the rungs follow each other along {@code toward} on the face that shows, so rung k's edge on that side
 * meets rung k+1's opposite edge, and within a band a rung meets itself the same way. The choice keeps both seams as
 * smooth as the pictures allow (the mean distance of the touching cells, as {@link GradientLadder#junction} measures a
 * seam), the best over the whole ladder at once.
 */
public final class FaceOrientation {

    private FaceOrientation() {}

    /** The edge across from {@code e}. */
    public static FaceFeatures.Edge opposite(FaceFeatures.Edge e) {
        switch (e) {
            case TOP: return FaceFeatures.Edge.BOTTOM;
            case BOTTOM: return FaceFeatures.Edge.TOP;
            case LEFT: return FaceFeatures.Edge.RIGHT;
            default: return FaceFeatures.Edge.LEFT;
        }
    }

    /**
     * The mean distance between {@code a}'s cells along its edge {@code ea} and {@code b}'s along {@code eb}, cell for
     * cell (both read along the edge the same way), open cells left out.
     */
    public static double seam(FaceFeatures a, FaceFeatures.Edge ea, FaceFeatures b, FaceFeatures.Edge eb) {
        float[] x = a.edgeBand(ea, 1), y = b.edgeBand(eb, 1);
        double sum = 0;
        int k = 0;
        for (int i = 0; i < x.length; i += 3) {
            if (Float.isNaN(x[i]) || Float.isNaN(y[i])) continue;
            double dl = x[i] - y[i], da = x[i + 1] - y[i + 1], db = x[i + 2] - y[i + 2];
            sum += Math.sqrt(dl * dl + da * da + db * db);
            k++;
        }
        return k == 0 ? 0 : sum / k;
    }

    /**
     * For each rung, the index of the option (one face per way it can be placed; a rung that can't turn has one) that
     * makes the ladder's seams along {@code toward} smoothest in all: each rung against itself (its band) and each pair
     * of neighbours.
     */
    public static int[] choose(List<List<FaceFeatures>> options, FaceFeatures.Edge toward) {
        int n = options.size();
        int[] pick = new int[n];
        if (n == 0) return pick;
        FaceFeatures.Edge back = opposite(toward);
        double[][] best = new double[n][];
        int[][] from = new int[n][];
        for (int k = 0; k < n; k++) {
            List<FaceFeatures> opts = options.get(k);
            best[k] = new double[opts.size()];
            from[k] = new int[opts.size()];
            for (int j = 0; j < opts.size(); j++) {
                double self = seam(opts.get(j), toward, opts.get(j), back);
                if (k == 0) {
                    best[k][j] = self;
                    continue;
                }
                double b = Double.POSITIVE_INFINITY;
                List<FaceFeatures> prev = options.get(k - 1);
                for (int i = 0; i < prev.size(); i++) {
                    double c = best[k - 1][i] + seam(prev.get(i), toward, opts.get(j), back);
                    if (c < b) {
                        b = c;
                        from[k][j] = i;
                    }
                }
                best[k][j] = b + self;
            }
        }
        int last = 0;
        for (int j = 1; j < best[n - 1].length; j++) if (best[n - 1][j] < best[n - 1][last]) last = j;
        pick[n - 1] = last;
        for (int k = n - 1; k > 0; k--) pick[k - 1] = from[k][pick[k]];
        return pick;
    }
}
