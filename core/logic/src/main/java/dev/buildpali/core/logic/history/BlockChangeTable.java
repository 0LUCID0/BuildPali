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
 * An edit's block changes, packed: a log of positions (PackedPos longs) with the block before and after as numbers in
 * the table's own palette, in plain arrays, in the order they came (an edit's batches go chunk by chunk, so an undo walks
 * the world the same way). Read as a {@code Map<BlockPos3i, BlockChange>}: one entry per position, its first before and
 * its last after.
 * <p>
 * It was a ConcurrentHashMap of a position, a BlockChange and a node per block: three objects and a hash-table insert
 * for every block an edit wrote. Then a hash index over the arrays, which still cost a cache miss per block on a table of
 * millions (a fifth of the server thread for a 4M set). Now recording is an append, and whether a position is new is one
 * bit in a 4096-bit set per 16³ section, the section looked up only when the log moves to another one. A position
 * written twice (overlapping shapes, a brush going over a spot again) stays twice in the log; the one-per-position form
 * is made only when something asks for it, and an undo or redo of a log without repeats writes the log as it is.
 * <p>
 * The palette keeps the very block objects it was given (by their equals: blocks carrying block-entity data compare by
 * identity), so an undo writes back exactly what was read. Thread-safe: every method takes the table's lock.
 */
final class BlockChangeTable extends AbstractMap<BlockPos3i, ChangeSetImpl.BlockChange> {

    // the log, oldest first
    private long[] keys = new long[16];
    private int[] before = new int[16];
    private int[] after = new int[16];
    private int size;

    // the positions the log has, a bit each: section (PackedPos with each coordinate's low 4 bits cleared) -> 64 longs
    private static final long SECTION_MASK = ~((0xFL << 38) | (0xFL << 12) | 0xFL);
    private final HashMap<Long, long[]> seen = new HashMap<Long, long[]>();
    private long seenSection = Long.MIN_VALUE;
    private long[] seenBits;
    private int distinct;

    // one entry per position, made on demand when the log has repeats (null: not made, or out of date)
    private Snapshot folded;
    private int[] foldedIndex;

    private Block[] palette = new Block[8];
    private int paletteSize;
    // SimpleBlocks by value (their equals is id + properties); every other block by the object itself: FabricBlockImpl's
    // equals is the id alone, and by equals the stairs of an edit all became the first one's state on undo.
    private final HashMap<Block, Integer> paletteIds = new HashMap<Block, Integer>();
    private final IdentityHashMap<Block, Integer> paletteIdentities = new IdentityHashMap<Block, Integer>();
    private Block recent1, recent2;   // runs of one block: a set's stone, a box's air
    private int recentId1 = -1, recentId2 = -1;

    /** A change at {@code packed}; for a position already recorded the map keeps its first before and takes this after. */
    synchronized void record(long packed, Block was, Block now) {
        int b = idOf(was);
        int a = idOf(now);
        if (size == keys.length) {
            int n = size * 2;
            keys = Arrays.copyOf(keys, n);
            before = Arrays.copyOf(before, n);
            after = Arrays.copyOf(after, n);
        }
        keys[size] = packed;
        before[size] = b;
        after[size] = a;
        size++;
        long section = packed & SECTION_MASK;
        if (section != seenSection) {
            long[] bits = seen.get(section);
            if (bits == null) {
                bits = new long[64];
                seen.put(section, bits);
            }
            seenSection = section;
            seenBits = bits;
        }
        int local = (int) (((packed >>> 38) & 15) << 8 | (packed & 15) << 4 | ((packed >>> 12) & 15));
        long bit = 1L << (local & 63);
        if ((seenBits[local >>> 6] & bit) == 0) {
            seenBits[local >>> 6] |= bit;
            distinct++;
        }
        folded = null;
        foldedIndex = null;
    }

    /**
     * One entry per position (first before, last after) and the palette they index: for a bulk undo or redo. A log
     * without repeats is that already, and is handed out as it is; the arrays are shared, read the first {@code size}.
     */
    synchronized Snapshot snapshot() {
        Block[] pal = Arrays.copyOf(palette, paletteSize);
        if (distinct == size) return new Snapshot(keys, before, after, size, pal);
        return fold(pal);
    }

    /** What {@link #snapshot()} returns. */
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

    /** The log folded to one entry per position, in the order positions first came; kept until the next record. */
    private Snapshot fold(Block[] pal) {
        if (folded == null) {
            long[] k = new long[distinct];
            int[] b = new int[distinct];
            int[] a = new int[distinct];
            int[] index = new int[tableSize(distinct)];
            int mask = index.length - 1;
            int n = 0;
            for (int e = 0; e < size; e++) {
                int u = find(index, k, keys[e], mask);
                if (u < 0) {
                    k[n] = keys[e];
                    b[n] = before[e];
                    a[n] = after[e];
                    put(index, keys[e], n, mask);
                    n++;
                } else {
                    a[u] = after[e];
                }
            }
            folded = new Snapshot(k, b, a, n, pal);
            foldedIndex = index;
        }
        return new Snapshot(folded.keys, folded.before, folded.after, folded.size, pal);
    }

    @Override
    public synchronized int size() {
        return distinct;
    }

    @Override
    public synchronized ChangeSetImpl.BlockChange get(Object key) {
        if (!(key instanceof BlockPos3i)) return null;
        BlockPos3i p = (BlockPos3i) key;
        fold(palette);
        int u = find(foldedIndex, folded.keys, PackedPos.pack(p.getX(), p.getY(), p.getZ()), foldedIndex.length - 1);
        return u < 0 ? null : new ChangeSetImpl.BlockChange(palette[folded.before[u]], palette[folded.after[u]]);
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

    /** An index at most half full for {@code n} entries. */
    private static int tableSize(int n) {
        int t = 16;
        while (t < n * 2) t <<= 1;
        return t;
    }

    private static int slot(long key, int mask) {
        long h = key * 0x9E3779B97F4A7C15L;
        return (int) (h ^ (h >>> 32)) & mask;
    }

    /** The entry holding {@code key}, -1 for none. {@code index}: slot -> entry + 1, 0 = free. */
    private static int find(int[] index, long[] k, long key, int mask) {
        for (int s = slot(key, mask); ; s = (s + 1) & mask) {
            int e = index[s] - 1;
            if (e < 0) return -1;
            if (k[e] == key) return e;
        }
    }

    private static void put(int[] index, long key, int e, int mask) {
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
