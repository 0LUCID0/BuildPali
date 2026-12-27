package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.ExactCells;
import dev.buildpali.core.logic.edit.pattern.SessionPatternContext;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.Arrays;
import java.util.function.BiConsumer;

/**
 * The cells of one edit whose pattern must know all of them before it can place any ({@link Pattern#needsAllCells}).
 * A cell written again later in the edit counts once, for the last write.
 */
final class WholeAreaCells {

    private long[] cells = new long[1024];
    /** Null for a cell that something else wrote afterwards. */
    private Pattern[] patterns = new Pattern[1024];
    private Block[] blocks = new Block[1024];
    private int size;

    int size() {
        return size;
    }

    void add(BlockPos3i pos, Pattern pattern, Block current) {
        if (size == cells.length) {
            cells = Arrays.copyOf(cells, size * 2);
            patterns = Arrays.copyOf(patterns, size * 2);
            blocks = Arrays.copyOf(blocks, size * 2);
        }
        cells[size] = PackedPos.pack(pos.getX(), pos.getY(), pos.getZ());
        patterns[size] = pattern;
        blocks[size++] = current;
    }

    /** {@code pos} was written with a block of its own: an earlier entry for it no longer counts. */
    void overwritten(BlockPos3i pos) {
        add(pos, null, null);
    }

    /** Evaluates every cell (see {@link ExactCells}) and hands over the blocks, in the order the cells came in. */
    void place(PatternContext context, BiConsumer<BlockPos3i, Block> write) {
        PatternContext ctx = context != null ? context : SessionPatternContext.of(null, null, 0L);
        keepLastWrites();
        ExactCells exact = ExactCells.open(ctx);
        try {
            boolean[] again = new boolean[size];
            Block[] placed = new Block[size];
            for (int i = 0; i < size; i++) {
                if (patterns[i] == null) continue;
                placed[i] = patterns[i].apply(ctx, at(i), blocks[i]);
                again[i] = exact.asked();
            }
            exact.decide();
            for (int i = 0; i < size; i++) {
                if (patterns[i] == null) continue;
                BlockPos3i pos = at(i);
                Block block = again[i] ? patterns[i].apply(ctx, pos, blocks[i]) : placed[i];
                if (block != null && block != blocks[i]) write.accept(pos, block);
            }
        } finally {
            exact.close(ctx);
        }
    }

    private BlockPos3i at(int i) {
        return BlockPos3i.of(PackedPos.unpackX(cells[i]), PackedPos.unpackY(cells[i]), PackedPos.unpackZ(cells[i]));
    }

    /** Drops every entry whose cell comes again later. */
    private void keepLastWrites() {
        int[] table = new int[Integer.highestOneBit(Math.max(size, 8)) * 4];   // index + 1 by cell, open addressing
        for (int i = size - 1; i >= 0; i--) {
            long h = cells[i] * 0x9E3779B97F4A7C15L;
            int slot = (int) (h >>> 32) & (table.length - 1);
            while (table[slot] != 0 && cells[table[slot] - 1] != cells[i]) slot = (slot + 1) & (table.length - 1);
            if (table[slot] != 0) patterns[i] = null;
            else table[slot] = i + 1;
        }
    }
}
