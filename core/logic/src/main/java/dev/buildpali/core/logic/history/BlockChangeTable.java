package dev.buildpali.core.logic.history;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

/**
 * An edit's block changes, packed: each position (a PackedPos long) with the block before and after it as numbers in
 * the table's own palette, in plain arrays, in the order they were first recorded (an edit's batches go chunk by chunk,
 * so an undo walks the world the same way). Read as a {@code Map<BlockPos3i, BlockChange>}.
 * <p>
 * It was a ConcurrentHashMap of a position, a BlockChange and a node per block: three objects and a hash-table insert
 * for every block an edit wrote, a fifth of an edit's time on the server thread, and every entry copied again at each
 * resize. BlockPos3i's hash also puts a 200×100×200 box on ~200k distinct values. Here a block costs 16 bytes and an
 * array write.
 * <p>
 * The palette keeps the very block objects it was given (by their equals: blocks carrying block-entity data compare by
 * identity), so an undo writes back exactly what was read. Thread-safe: every method takes the table's lock.
 */
final class BlockChangeTable extends AbstractMap<BlockPos3i, ChangeSetImpl.BlockChange> {

    // entries, first-recorded first
    private long[] keys = new long[16];
    private int[] before = new int[16];
    private int[] after = new int[16];
    private int size;

    // open-addressed index: slot -> entry + 1, 0 = free; at most half full
    private int[] index = new int[32];

    private Block[] palette = new Block[8];
    private int paletteSize;
    // SimpleBlocks by value (their equals is id + properties); every other block by the object itself: FabricBlockImpl's
    // equals is the id alone, and by equals the stairs of an edit all became the first one's state on undo.
    private final HashMap<Block, Integer> paletteIds = new HashMap<Block, Integer>();
    private final IdentityHashMap<Block, Integer> paletteIdentities = new IdentityHashMap<Block, Integer>();
    private Block recent1, recent2;   // runs of one block: a set's stone, a box's air
    private int recentId1 = -1, recentId2 = -1;

    /** A change at {@code packed}; a position already recorded keeps its first before and takes the new after. */
    synchronized void record(long packed, Block was, Block now) {
        int a = idOf(now);
        int e = find(packed);
        if (e >= 0) {
            after[e] = a;
            return;
        }
        add(packed, idOf(was), a);
    }

    /** Positions, befores and afters as they stand, and the palette they index: for a bulk undo or redo. */
    synchronized Snapshot snapshot() {
        return new Snapshot(keys, before, after, size, Arrays.copyOf(palette, paletteSize));
    }

    /** What {@link #snapshot()} returns; the arrays are shared, read only the first {@code size} entries. */
    static final class Snapshot {
        final long[] keys;
        final int[] before;
        final int[] after;
        final int size;
        final Block[] palette;

        Snapshot(long[] keys, int[] before, int[] after, int size, Block[] palette) {
            this.keys = keys;
            this.before = before;
            this.after = after;
            this.size = size;
            this.palette = palette;
        }

        BlockPos3i pos(int e) {
            long p = keys[e];
            return new BlockPos3i(PackedPos.unpackX(p), PackedPos.unpackY(p), PackedPos.unpackZ(p));
        }
    }

    @Override
    public synchronized int size() {
        return size;
    }

    @Override
    public synchronized ChangeSetImpl.BlockChange get(Object key) {
        if (!(key instanceof BlockPos3i)) return null;
        BlockPos3i p = (BlockPos3i) key;
        int e = find(PackedPos.pack(p.getX(), p.getY(), p.getZ()));
        return e < 0 ? null : new ChangeSetImpl.BlockChange(palette[before[e]], palette[after[e]]);
    }

    @Override
    public boolean containsKey(Object key) {
        return get(key) != null;
    }

    @Override
    public Set<Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange>> entrySet() {
        return new AbstractSet<Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange>>() {
            @Override
            public int size() {
                return BlockChangeTable.this.size();
            }

            @Override
            public Iterator<Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange>> iterator() {
                final Snapshot s = snapshot();
                return new Iterator<Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange>>() {
                    int e = 0;

                    @Override
                    public boolean hasNext() {
                        return e < s.size;
                    }

                    @Override
                    public Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange> next() {
                        if (e >= s.size) throw new NoSuchElementException();
                        Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange> out = new SimpleImmutableEntry<BlockPos3i, ChangeSetImpl.BlockChange>(
                            s.pos(e), new ChangeSetImpl.BlockChange(s.palette[s.before[e]], s.palette[s.after[e]]));
                        e++;
                        return out;
                    }
                };
            }
        };
    }

    private int idOf(Block b) {
        if (recentId1 >= 0 && b == recent1) return recentId1;
        if (recentId2 >= 0 && b == recent2) {
            int id = recentId2;
            recent2 = recent1;
            recentId2 = recentId1;
            recent1 = b;
            recentId1 = id;
            return id;
        }
        Map<Block, Integer> ids = b instanceof SimpleBlock ? paletteIds : paletteIdentities;
        Integer id = ids.get(b);
        if (id == null) {
            if (paletteSize == palette.length) palette = Arrays.copyOf(palette, paletteSize * 2);
            palette[paletteSize] = b;
            id = paletteSize++;
            ids.put(b, id);
        }
        recent2 = recent1;
        recentId2 = recentId1;
        recent1 = b;
        recentId1 = id;
        return id;
    }

    private static int slot(long key, int mask) {
        long h = key * 0x9E3779B97F4A7C15L;
        return (int) (h ^ (h >>> 32)) & mask;
    }

    private int find(long key) {
        int mask = index.length - 1;
        for (int s = slot(key, mask); ; s = (s + 1) & mask) {
            int e = index[s] - 1;
            if (e < 0) return -1;
            if (keys[e] == key) return e;
        }
    }

    private void add(long key, int b, int a) {
        if (size == keys.length) {
            int n = size * 2;
            keys = Arrays.copyOf(keys, n);
            before = Arrays.copyOf(before, n);
            after = Arrays.copyOf(after, n);
        }
        keys[size] = key;
        before[size] = b;
        after[size] = a;
        size++;
        if (size * 2 > index.length) {
            index = new int[index.length * 2];
            int mask = index.length - 1;
            for (int e = 0; e < size; e++) put(keys[e], e, mask);
        } else {
            put(key, size - 1, index.length - 1);
        }
    }

    private void put(long key, int e, int mask) {
        int s = slot(key, mask);
        while (index[s] != 0) s = (s + 1) & mask;
        index[s] = e + 1;
    }

    /** The table's lowest and highest corners, or null when empty. */
    synchronized int[] bounds() {
        if (size == 0) return null;
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (int e = 0; e < size; e++) {
            long p = keys[e];
            int x = PackedPos.unpackX(p), y = PackedPos.unpackY(p), z = PackedPos.unpackZ(p);
            if (x < b[0]) b[0] = x;
            if (y < b[1]) b[1] = y;
            if (z < b[2]) b[2] = z;
            if (x > b[3]) b[3] = x;
            if (y > b[4]) b[4] = y;
            if (z > b[5]) b[5] = z;
        }
        return b;
    }
}
