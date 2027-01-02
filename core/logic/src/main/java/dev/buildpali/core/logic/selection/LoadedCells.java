package dev.buildpali.core.logic.selection;

/**
 * Which cells of a box a preview reads, so that looking at a selection never loads land and never holds the server:
 * only chunks already loaded, no section that is empty, and a bounded number of the rest.
 */
public final class LoadedCells {

    /** Cells read for one preview at most; about 10 ms. */
    public static final int MAX_READ = 1_000_000;
    /** Chunks looked at on each side of where the player is or looks: what is further away is not loaded for them. */
    public static final int CHUNKS_AROUND = 64;

    /** A loaded chunk. */
    public interface Chunk<S> {
        /** Whether the 16 blocks high section has only air, or is none. */
        boolean isEmpty(int sectionY);

        S at(int x, int y, int z);
    }

    /** The world's chunks. */
    public interface Chunks<S> {
        /** The chunk if it is loaded now, else null; it must not load it. */
        Chunk<S> loaded(int chunkX, int chunkZ);
    }

    /** What takes the cells. */
    public interface Taker<S> {
        /** @return whether it takes more */
        boolean take(int x, int y, int z, S state);
    }

    private LoadedCells() {}

    /**
     * Hands {@code to} the cells between {@code min} and {@code max} (each x, y, z; both included).
     *
     * @return whether every cell was read or known to be empty
     */
    public static <S> boolean each(int[] min, int[] max, int nearChunkX, int nearChunkZ, int maxRead, Chunks<S> world, Taker<S> to) {
        int cx0 = Math.max(min[0] >> 4, nearChunkX - CHUNKS_AROUND), cx1 = Math.min(max[0] >> 4, nearChunkX + CHUNKS_AROUND);
        int cz0 = Math.max(min[2] >> 4, nearChunkZ - CHUNKS_AROUND), cz1 = Math.min(max[2] >> 4, nearChunkZ + CHUNKS_AROUND);
        boolean whole = cx0 == min[0] >> 4 && cx1 == max[0] >> 4 && cz0 == min[2] >> 4 && cz1 == max[2] >> 4;
        int left = maxRead;
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                Chunk<S> chunk = world.loaded(cx, cz);
                if (chunk == null) {
                    whole = false;
                    continue;
                }
                int x0 = Math.max(min[0], cx << 4), x1 = Math.min(max[0], (cx << 4) + 15);
                int z0 = Math.max(min[2], cz << 4), z1 = Math.min(max[2], (cz << 4) + 15);
                for (int sy = min[1] >> 4; sy <= max[1] >> 4; sy++) {
                    if (chunk.isEmpty(sy)) continue;
                    int y0 = Math.max(min[1], sy << 4), y1 = Math.min(max[1], (sy << 4) + 15);
                    left -= (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1);
                    if (left < 0) return false;
                    for (int y = y0; y <= y1; y++) {
                        for (int z = z0; z <= z1; z++) {
                            for (int x = x0; x <= x1; x++) {
                                if (!to.take(x, y, z, chunk.at(x, y, z))) return false;
                            }
                        }
                    }
                }
            }
        }
        return whole;
    }
}
