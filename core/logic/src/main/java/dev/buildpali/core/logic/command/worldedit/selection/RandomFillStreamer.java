package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.pattern.RandomPattern;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Fills a box with a random choice of fixed blocks, generating chunk columns in parallel because each cell's choice
 * depends only on its position and the seed; columns are submitted in the same order and with the same cells as the
 * sequential streaming path, so the result and the history are unchanged.
 */
final class RandomFillStreamer {

    private RandomFillStreamer() {}

    /** Whether {@code pattern} is a random choice of at least two fixed blocks, the only case streamed here. */
    static boolean handles(Object pattern) {
        if (!(pattern instanceof RandomPattern)) return false;
        RandomPattern random = (RandomPattern) pattern;
        if (random.size() < 2 || random.getBlocks().size() != random.size()) return false;
        // Repeated blocks could make whole sections uniform, which the sequential path writes as boxes instead.
        int[] ids = paletteIds(random.getBlocks());
        for (int i = 1; i < ids.length; i++) {
            for (int j = 0; j < i; j++) {
                if (ids[i] == ids[j]) return false;
            }
        }
        return true;
    }

    private static int[] paletteIds(List<Block> blocks) {
        int[] ids = new int[blocks.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = GlobalBlockPalette.getOrCreateId(blocks.get(i));
        return ids;
    }

    static final class Column {
        final int cx;
        final int cz;
        final long[] positions;
        final int[] ids;

        Column(int cx, int cz, long[] positions, int[] ids) {
            this.cx = cx;
            this.cz = cz;
            this.positions = positions;
            this.ids = ids;
        }
    }

    /** Writes the box through {@code session} and returns the number of cells written. */
    static int execute(AsyncEditSession session, RandomPattern pattern, long seed,
                       int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        int[] ids = paletteIds(pattern.getBlocks());
        int minCx = minX >> 4, maxCx = maxX >> 4, minCz = minZ >> 4, maxCz = maxZ >> 4;
        int depth = maxCz - minCz + 1;
        int columns = (maxCx - minCx + 1) * depth;
        // A window of a few columns per core keeps memory bounded on huge boxes while every core stays busy.
        int window = Math.max(4, 4 * Runtime.getRuntime().availableProcessors());
        int total = 0;
        for (int start = 0; start < columns; start += window) {
            Column[] built = IntStream.range(start, Math.min(columns, start + window)).parallel()
                .mapToObj(i -> column(pattern, seed, ids, minCx + i / depth, minCz + i % depth,
                    minX, minY, minZ, maxX, maxY, maxZ))
                .toArray(Column[]::new);
            for (Column column : built) {
                total += column.positions.length;
                BatchOperation batch = session.createPackedBatch(column.cx, column.cz, column.positions, column.ids);
                session.submitPreDecidedBatches(Collections.singletonList(batch));
            }
        }
        return total;
    }

    // Same cell order as the sequential path: section by section upwards, then y, z, x.
    static Column column(RandomPattern pattern, long seed, int[] ids, int cx, int cz,
                                 int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        int x0 = Math.max(minX, cx << 4), x1 = Math.min(maxX, (cx << 4) + 15);
        int z0 = Math.max(minZ, cz << 4), z1 = Math.min(maxZ, (cz << 4) + 15);
        int n = (x1 - x0 + 1) * (maxY - minY + 1) * (z1 - z0 + 1);
        long[] positions = new long[n];
        int[] out = new int[n];
        int k = 0;
        for (int y = minY; y <= maxY; y++) {
            for (int z = z0; z <= z1; z++) {
                for (int x = x0; x <= x1; x++) {
                    positions[k] = PackedPos.pack(x, y, z);
                    out[k++] = ids[pattern.choiceAt(seed, x, y, z)];
                }
            }
        }
        return new Column(cx, cz, positions, out);
    }
}
