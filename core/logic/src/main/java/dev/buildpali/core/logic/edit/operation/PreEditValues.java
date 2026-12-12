package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * The blocks an edit's cells held before the edit wrote them, kept per 16x16x16 section so neighbour reads of a large
 * edit still see the pre-edit world after its first changes were handed to the queue (roadmap 1, step 4).
 * <p>
 * Written before a change is handed over, so a reader that read the world first and then finds no entry here knows the
 * world value it read was not yet this edit's. The first value of a cell is kept (a cell written twice keeps its
 * original). Thread-safe without locks on the read path.
 */
public final class PreEditValues {

    // a cell that held nothing (a world that answers null) is remembered as this, so it still reads as nothing
    private static final Object NOTHING = new Object();

    private final ConcurrentHashMap<Long, AtomicReferenceArray<Object>> sections = new ConcurrentHashMap<>();
    private volatile boolean empty = true;

    private static long section(int x, int y, int z) {
        return ((long) (x >> 4) & 0x3FFFFFL) << 42 | ((long) (z >> 4) & 0x3FFFFFL) << 20 | ((long) (y >> 4) & 0xFFFFFL);
    }

    private static int index(int x, int y, int z) {
        return ((y & 15) << 8) | ((z & 15) << 4) | (x & 15);
    }

    /** Keeps {@code before} (null: the cell held nothing) as the cell's pre-edit block unless the cell already has one. */
    public void remember(BlockPos3i pos, Block before) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        AtomicReferenceArray<Object> s = sections.computeIfAbsent(section(x, y, z), k -> new AtomicReferenceArray<>(4096));
        s.compareAndSet(index(x, y, z), null, before != null ? before : NOTHING);
        empty = false;
    }

    /** Whether this edit already handed a change for the cell to the queue (its pre-edit block is remembered). */
    public boolean has(BlockPos3i pos) {
        return raw(pos) != null;
    }

    /** The cell's pre-edit block; null if it held nothing or is not remembered (ask {@link #has} first). */
    public Block before(BlockPos3i pos) {
        Object o = raw(pos);
        return o == null || o == NOTHING ? null : (Block) o;
    }

    private Object raw(BlockPos3i pos) {
        if (empty) return null;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        AtomicReferenceArray<Object> s = sections.get(section(x, y, z));
        return s == null ? null : s.get(index(x, y, z));
    }

    /** Whether no cell is remembered. */
    public boolean isEmpty() {
        return empty;
    }

    /** Forgets every cell (the next edit starts over). */
    public void clear() {
        sections.clear();
        empty = true;
    }
}
