package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * The cells {@code region} leaves whole and the columns drawn round the gap, worked out once over the box: which
 * cell owns each column, the cells kept, and the left-out cells' columns within a cell's width of a kept cell,
 * drawn as wall: that closes the maze and fills the left-out rooms beside it, which would otherwise stand as
 * hollow rooms no one can reach (12 of 155 open spots in a round maze round a 3 x 3 pillar).
 */
final class PolarCut {
    final int minX, minZ, w, d;
    final int[] owner;
    final boolean[] keep, edge;
    /** Only cells of the outer ring were cut. */
    final boolean rimOnly;

    private PolarCut(int minX, int minZ, int w, int d, int[] owner, boolean[] keep, boolean[] edge, boolean rimOnly) {
        this.minX = minX;
        this.minZ = minZ;
        this.w = w;
        this.d = d;
        this.owner = owner;
        this.keep = keep;
        this.edge = edge;
        this.rimOnly = rimOnly;
    }

    /** The column's index in the box, -1 outside it. */
    int index(int x, int z) {
        int ix = x - minX, iz = z - minZ;
        return ix < 0 || iz < 0 || ix >= w || iz >= d ? -1 : ix * d + iz;
    }

    /**
     * A cell is cut when any column it owns, or one beside them in the maze, is left out on a walking layer or a
     * slab; of the rest, the largest joined part is kept. Null when nothing is cut.
     *
     * @throws CutAway when fewer than two cells are left
     */
    static PolarCut of(PolarDrawing probe, MazeLevels levels, java.util.function.Predicate<BlockPos3i> region,
                  int minX, int minZ, int maxX, int maxZ) {
        PolarMaze.Grid g = probe.g;
        int w = maxX - minX + 1, d = maxZ - minZ + 1;
        int[] owner = new int[w * d];
        boolean[] ok = new boolean[w * d];
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                int c = probe.cellAt(minX + x + 0.5, minZ + z + 0.5);
                owner[x * d + z] = c;
                ok[x * d + z] = c < 0 || columnAllowed(minX + x, minZ + z, levels, region);
            }
        }
        boolean[] cut = new boolean[g.size()];
        boolean any = false;
        int[][] steps = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                int c = owner[x * d + z];
                if (c < 0 || cut[c]) continue;
                for (int[] s : steps) {
                    int nx = x + s[0], nz = z + s[1];
                    if (nx < 0 || nz < 0 || nx >= w || nz >= d) continue;
                    if (!ok[nx * d + nz]) { cut[c] = true; any = true; break; }
                }
            }
        }
        if (!any) return null;
        boolean rimOnly = true;
        int rim = g.rings() - 1;
        for (int c = 0; c < cut.length && rimOnly; c++) if (cut[c] && g.ring(c) != rim) rimOnly = false;
        // the largest joined part of what is left
        int[] part = new int[g.size()];
        Arrays.fill(part, -1);
        int parts = 0, best = -1, bestSize = 0;
        ArrayDeque<Integer> todo = new ArrayDeque<>();
        for (int s = 0; s < g.size(); s++) {
            if (cut[s] || part[s] >= 0) continue;
            int size = 0;
            part[s] = parts;
            todo.add(s);
            while (!todo.isEmpty()) {
                int c = todo.poll();
                size++;
                for (int m : g.neighbours(c)) if (!cut[m] && part[m] < 0) { part[m] = parts; todo.add(m); }
            }
            if (size > bestSize) { bestSize = size; best = parts; }
            parts++;
        }
        if (bestSize < 2) throw new PolarMaze.CutAway();
        boolean[] keep = new boolean[g.size()];
        for (int c = 0; c < keep.length; c++) keep[c] = part[c] == best;
        // left-out columns within a cell's width (any way, corners too) of a kept cell's column
        int wall = probe.cell;
        boolean[] edge = new boolean[w * d];
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                int c = owner[x * d + z];
                if (c < 0 || keep[c]) continue;
                search:
                for (int dx = -wall; dx <= wall; dx++) {
                    int nx = x + dx;
                    if (nx < 0 || nx >= w) continue;
                    for (int dz = -wall; dz <= wall; dz++) {
                        int nz = z + dz;
                        if (nz < 0 || nz >= d) continue;
                        int m = owner[nx * d + nz];
                        if (m >= 0 && keep[m]) { edge[x * d + z] = true; break search; }
                    }
                }
            }
        }
        return new PolarCut(minX, minZ, w, d, owner, keep, edge, rimOnly);
    }

    /** Whether people can rely on column {@code (x, z)}: its walking layers and slabs are all in {@code region}. */
    static boolean columnAllowed(int x, int z, MazeLevels levels, java.util.function.Predicate<BlockPos3i> region) {
        for (int l = 0; l < levels.count(); l++) {
            for (int y = levels.floor(l); y <= Math.min(levels.top(l), levels.floor(l) + 1); y++) {
                if (!region.test(BlockPos3i.of(x, y, z))) return false;
            }
            if (l + 1 < levels.count() && !region.test(BlockPos3i.of(x, levels.slab(l), z))) return false;
        }
        return true;
    }
}
