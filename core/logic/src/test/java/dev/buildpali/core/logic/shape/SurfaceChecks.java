package dev.buildpali.core.logic.shape;

/**
 * Surface smoothness checks shared by the round-shape rule tests and the smoothing tests, so both judge a surface the
 * same way: isolated blocks, pits and pimples on the top surface, and columns the solid crosses more than once.
 */
public final class SurfaceChecks {

    /** Whether a block is solid at a position. */
    public interface Solid {
        boolean at(int x, int y, int z);
    }

    private SurfaceChecks() {}

    /** Solid blocks in the box with five or six open faces. */
    public static int isolatedBlocks(Solid s, int x0, int y0, int z0, int x1, int y1, int z1) {
        int n = 0;
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    if (!s.at(x, y, z)) continue;
                    int empty = (s.at(x + 1, y, z) ? 0 : 1) + (s.at(x - 1, y, z) ? 0 : 1) + (s.at(x, y + 1, z) ? 0 : 1)
                        + (s.at(x, y - 1, z) ? 0 : 1) + (s.at(x, y, z + 1) ? 0 : 1) + (s.at(x, y, z - 1) ? 0 : 1);
                    if (empty >= 5) n++;
                }
            }
        }
        return n;
    }

    /**
     * Columns whose top height is below all four neighbours' (a pit) or above all of them (a pimple); {@code top} is
     * indexed [x][z], {@code Integer.MIN_VALUE} where a column has no block, and the border and columns next to an
     * empty column are not judged.
     */
    public static int topPitsAndPimples(int[][] top) {
        int n = 0;
        for (int i = 1; i < top.length - 1; i++) {
            for (int j = 1; j < top[i].length - 1; j++) {
                if (top[i][j] == Integer.MIN_VALUE) continue;
                int a = top[i - 1][j], b = top[i + 1][j], c = top[i][j - 1], d = top[i][j + 1];
                if (a == Integer.MIN_VALUE || b == Integer.MIN_VALUE || c == Integer.MIN_VALUE || d == Integer.MIN_VALUE) {
                    continue;
                }
                if (top[i][j] < Math.min(Math.min(a, b), Math.min(c, d))) n++;
                if (top[i][j] > Math.max(Math.max(a, b), Math.max(c, d))) n++;
            }
        }
        return n;
    }

    /** Vertical columns in the box that the solid crosses in more than one run. */
    public static int columnsWithTwoRuns(Solid s, int x0, int y0, int z0, int x1, int y1, int z1) {
        int n = 0;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int runs = 0;
                boolean in = false;
                for (int y = y0; y <= y1; y++) {
                    boolean now = s.at(x, y, z);
                    if (now && !in) runs++;
                    in = now;
                }
                if (runs > 1) n++;
            }
        }
        return n;
    }
}
