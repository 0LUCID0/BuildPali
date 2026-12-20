package dev.buildpali.core.logic.physics;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Decides whether a shell holds water: water poured inside must not reach the outside of the box.
 *
 * <p>Water moves face to face only, so a shell closed face to face is watertight even where its blocks meet the
 * outside along an edge. Two modes:
 * <ul>
 *   <li>closed (no level): everything open that touches the start through faces; it leaks when it reaches any face
 *       of the box. This is the test for a hollow sphere or a sealed room;</li>
 *   <li>bowl (a level): only open cells at or below the level; it leaks when it reaches a side or the bottom of the
 *       box, so a bowl open at the top holds water up to its rim.</li>
 * </ul>
 * <p>The openings are the cells of the leak that are walled in on all but one considered side (six sides when
 * closed, five without "up" for a bowl) and touch a cell that is not: the hole in the wall, or the open top of a
 * bowl checked as closed.
 */
public final class WaterCheck {

    private static final int SAMPLES = 5;
    // the six face directions; index 2 is up
    private static final int[][] DIRS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    private static final int UP = 2;

    /** Why the check could not start. */
    public enum Status { CHECKED, START_BLOCKED, START_OUTSIDE, START_ABOVE_LEVEL }

    /**
     * The outcome: whether water leaks, how many cells it filled inside the box, the first cell where it leaves the
     * box, the number of openings and the first few of them (world coordinates, {@code {x, y, z}}).
     */
    public static final class Result {
        private final Status status;
        private final boolean leaks;
        private final int filled, openings;
        private final int[] exit;
        private final List<int[]> openingSamples;

        Result(Status status, boolean leaks, int filled, int[] exit, int openings, List<int[]> openingSamples) {
            this.status = status;
            this.leaks = leaks;
            this.filled = filled;
            this.exit = exit;
            this.openings = openings;
            this.openingSamples = openingSamples;
        }

        static Result failed(Status status) {
            return new Result(status, false, 0, null, 0, Collections.<int[]>emptyList());
        }

        public Status status() { return status; }
        public boolean leaks() { return leaks; }
        public int filled() { return filled; }
        /** Where the water leaves the box, or null when it does not. */
        public int[] exit() { return exit; }
        public int openings() { return openings; }
        public List<int[]> openingSamples() { return openingSamples; }
    }

    private WaterCheck() {}

    /** Closed check from the cell {@code start}. */
    public static Result closed(PhysicsGrid grid, int[] start) {
        return run(grid, start, Integer.MAX_VALUE);
    }

    /** Bowl check: water from {@code start} filled up to {@code level} (inclusive). */
    public static Result bowl(PhysicsGrid grid, int[] start, int level) {
        return run(grid, start, level);
    }

    private static Result run(PhysicsGrid grid, int[] start, int level) {
        boolean bowl = level != Integer.MAX_VALUE;
        if (!grid.inside(start[0], start[1], start[2])) return Result.failed(Status.START_OUTSIDE);
        if (!grid.get(start[0], start[1], start[2]).waterOpen()) return Result.failed(Status.START_BLOCKED);
        if (start[1] > level) return Result.failed(Status.START_ABOVE_LEVEL);

        int sx = grid.maxX() - grid.minX() + 1, sy = grid.maxY() - grid.minY() + 1, sz = grid.maxZ() - grid.minZ() + 1;
        boolean[] seen = new boolean[sx * sy * sz];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        List<int[]> region = new ArrayList<>();
        queue.add(start.clone());
        seen[index(grid, start[0], start[1], start[2], sy, sz)] = true;
        int[] exit = null;
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            region.add(c);
            for (int d = 0; d < 6; d++) {
                int x = c[0] + DIRS[d][0], y = c[1] + DIRS[d][1], z = c[2] + DIRS[d][2];
                if (!grid.inside(x, y, z)) {
                    // leaving the box: any face when closed; for a bowl only sideways or down, water does not rise
                    if (exit == null && (!bowl || d != UP)) exit = c;
                    continue;
                }
                if (y > level) continue;
                int i = index(grid, x, y, z, sy, sz);
                if (seen[i] || !grid.get(x, y, z).waterOpen()) continue;
                seen[i] = true;
                queue.add(new int[]{x, y, z});
            }
        }
        if (exit == null) return new Result(Status.CHECKED, false, region.size(), null, 0, Collections.<int[]>emptyList());

        // openings: walled-in cells of the leak next to a cell that is not walled in (or next to the box edge)
        boolean[] walled = walledIn(grid, bowl, sx, sy, sz);
        List<int[]> samples = new ArrayList<>();
        int openings = 0;
        for (int[] c : region) {
            if (!walled[index(grid, c[0], c[1], c[2], sy, sz)]) continue;
            boolean edge = false;
            for (int d = 0; d < 6 && !edge; d++) {
                if (bowl && d == UP) continue;
                int x = c[0] + DIRS[d][0], y = c[1] + DIRS[d][1], z = c[2] + DIRS[d][2];
                if (!grid.inside(x, y, z)) edge = true;
                else if (y <= level && seen[index(grid, x, y, z, sy, sz)] && !walled[index(grid, x, y, z, sy, sz)]) edge = true;
            }
            if (edge) {
                openings++;
                if (samples.size() < SAMPLES) samples.add(c);
            }
        }
        return new Result(Status.CHECKED, true, region.size(), exit, openings, samples);
    }

    /**
     * For every cell, whether at most one considered direction reaches the box edge without meeting a
     * water-blocking cell. One pass per direction: a cell escapes when its neighbour is outside the box, or open and
     * escaping itself.
     */
    private static boolean[] walledIn(PhysicsGrid grid, boolean bowl, int sx, int sy, int sz) {
        byte[] openDirs = new byte[sx * sy * sz];
        boolean[] escapes = new boolean[openDirs.length];
        for (int d = 0; d < 6; d++) {
            if (bowl && d == UP) continue;
            int dx = DIRS[d][0], dy = DIRS[d][1], dz = DIRS[d][2];
            for (int i = 0; i < sx; i++) {
                int lx = dx > 0 ? sx - 1 - i : i;
                for (int j = 0; j < sy; j++) {
                    int ly = dy > 0 ? sy - 1 - j : j;
                    for (int k = 0; k < sz; k++) {
                        int lz = dz > 0 ? sz - 1 - k : k;
                        int nx = lx + dx, ny = ly + dy, nz = lz + dz;
                        boolean esc;
                        if (nx < 0 || ny < 0 || nz < 0 || nx >= sx || ny >= sy || nz >= sz) esc = true;
                        else if (!grid.get(grid.minX() + nx, grid.minY() + ny, grid.minZ() + nz).waterOpen()) esc = false;
                        else esc = escapes[(nx * sy + ny) * sz + nz];
                        int idx = (lx * sy + ly) * sz + lz;
                        escapes[idx] = esc;
                        if (esc) openDirs[idx]++;
                    }
                }
            }
        }
        boolean[] walled = new boolean[openDirs.length];
        for (int i = 0; i < walled.length; i++) walled[i] = openDirs[i] <= 1;
        return walled;
    }

    private static int index(PhysicsGrid grid, int x, int y, int z, int sy, int sz) {
        return ((x - grid.minX()) * sy + (y - grid.minY())) * sz + (z - grid.minZ());
    }
}
