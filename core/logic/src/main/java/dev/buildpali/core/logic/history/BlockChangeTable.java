package dev.buildpali.core.logic.history;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * An edit's block changes, packed: a log of positions (PackedPos longs) with per-cell palette indices alongside
 * compressed whole-section snapshots when an entire 16³ section changes without block entities.
 * <p>
 * Sparse edits use the append-only packed log and a 4096-bit seen bitmap per section; high-density section fills
 * store a {@link SectionEntry} with compressed before/after snapshots instead of 4096 individual records. A section
 * lives in either the per-cell log or {@link #sections}, never both: mixed edits demote gracefully to the per-cell log.
 * Thread-safe: every mutator and reader takes the table's lock.
 *
 * <p>Parts: sparse packed log and whole-section recording · folded snapshots and disk reconstruction · bounds, memory sizing, and Map view
 */
final class BlockChangeTable extends AbstractMap<BlockPos3i, ChangeSetImpl.BlockChange> {

    // the log, oldest first, stored in fixed-size pages after page 0 reaches PAGE_SIZE so large edits never copy
    // multi-megabyte arrays when growing
    static final int PAGE_SHIFT = 14;
    static final int PAGE_SIZE = 1 << PAGE_SHIFT;
    static final int PAGE_MASK = PAGE_SIZE - 1;
    private long[][] keysPages = new long[1][];
    private int[][] beforePages = new int[1][];
    private int[][] afterPages = new int[1][];
    private int pageCount = 1;
    private long[] curKeys = new long[16];
    private int[] curBefore = new int[16];
    private int[] curAfter = new int[16];
    private int capacity = 16;
    private int size;

    {
        keysPages[0] = curKeys;
        beforePages[0] = curBefore;
        afterPages[0] = curAfter;
    }

    // the positions the log has, a bit each: section (PackedPos with each coordinate's low 4 bits cleared) -> 64 longs
    private static final long SECTION_MASK = PackedPos.SECTION_MASK;
    private final HashMap<Long, long[]> seen = new HashMap<Long, long[]>();
    private long seenSection = Long.MIN_VALUE;
    private long[] seenBits;
    private int distinct;

    // whole-section compressed entries, disjoint from `seen`
    private final LinkedHashMap<Long, SectionEntry> sections = new LinkedHashMap<Long, SectionEntry>();
    private int sectionChangedTotal;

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

    static boolean sameBlock(Block a, Block b) {
        return BulkBlockWriter.sameBlock(a, b);
    }

    /** A change at {@code packed}; for a position already recorded the map keeps its first before and takes this after. */
    synchronized void record(long packed, Block was, Block now) {
        if (!sections.isEmpty()) {
            long sectionKey = packed & SECTION_MASK;
            SectionEntry prev = sections.remove(sectionKey);
            if (prev != null) {
                sectionChangedTotal -= prev.changedCount;
                expandSectionToLog(prev);
            }
        }
        appendCell(packed, was, now);
    }

    /**
     * Records a whole 16x16x16 section transition into compressed before/after snapshots when disjoint from sparse
     * per-cell records; expands into the existing cell log if that section was already tracked cell-by-cell.
     */
    synchronized void recordSection(int sx, int sy, int sz,
                                    Block[] beforePalette, short[] beforeIndicesOrNull,
                                    Block[] afterPalette, short[] afterIndicesOrNull) {
        CompressedSection beforeSec = CompressedSection.encode(beforePalette, beforeIndicesOrNull);
        CompressedSection afterSec = CompressedSection.encode(afterPalette, afterIndicesOrNull);
        long sectionKey = PackedPos.pack(sx << 4, sy << 4, sz << 4);

        if (seen.containsKey(sectionKey)) {
            int bx = sx << 4, by = sy << 4, bz = sz << 4;
            short[] bIdx = beforeSec.unpackIndicesOrNull();
            Block[] bPal = beforeSec.palette();
            short[] aIdx = afterSec.unpackIndicesOrNull();
            Block[] aPal = afterSec.palette();
            int idx = 0;
            for (int ly = 0; ly < 16; ly++) {
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        Block b = bIdx == null ? bPal[0] : bPal[bIdx[idx] & 0xFFFF];
                        Block a = aIdx == null ? aPal[0] : aPal[aIdx[idx] & 0xFFFF];
                        idx++;
                        if (!sameBlock(b, a)) {
                            appendCell(PackedPos.pack(bx + lx, by + ly, bz + lz), b, a);
                        }
                    }
                }
            }
            return;
        }

        SectionEntry existing = sections.get(sectionKey);
        CompressedSection trueBefore = existing != null ? existing.before : beforeSec;
        SectionEntry next = SectionEntry.create(sx, sy, sz, trueBefore, afterSec);
        if (existing != null) {
            sectionChangedTotal -= existing.changedCount;
            if (next == null) {
                sections.remove(sectionKey);
                return;
            }
            sections.put(sectionKey, next);
            sectionChangedTotal += next.changedCount;
            return;
        }
        if (next != null) {
            sections.put(sectionKey, next);
            sectionChangedTotal += next.changedCount;
        }
    }

    private void expandSectionToLog(SectionEntry entry) {
        int bx = entry.sectionX << 4, by = entry.sectionY << 4, bz = entry.sectionZ << 4;
        short[] bIdx = entry.before.unpackIndicesOrNull();
        Block[] bPal = entry.before.palette();
        short[] aIdx = entry.after.unpackIndicesOrNull();
        Block[] aPal = entry.after.palette();
        int idx = 0;
        for (int ly = 0; ly < 16; ly++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    Block b = bIdx == null ? bPal[0] : bPal[bIdx[idx] & 0xFFFF];
                    Block a = aIdx == null ? aPal[0] : aPal[aIdx[idx] & 0xFFFF];
                    idx++;
                    if (!sameBlock(b, a)) {
                        appendCell(PackedPos.pack(bx + lx, by + ly, bz + lz), b, a);
                    }
                }
            }
        }
    }

    private void appendCell(long packed, Block was, Block now) {
        int b = idOf(was);
        int a = idOf(now);
        if (size == capacity) {
            ensureCapacity();
        }
        int off = size & PAGE_MASK;
        curKeys[off] = packed;
        curBefore[off] = b;
        curAfter[off] = a;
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

    private void ensureCapacity() {
        if (size < PAGE_SIZE) {
            int n = Math.min(PAGE_SIZE, capacity * 4);
            curKeys = Arrays.copyOf(curKeys, n);
            curBefore = Arrays.copyOf(curBefore, n);
            curAfter = Arrays.copyOf(curAfter, n);
            keysPages[0] = curKeys;
            beforePages[0] = curBefore;
            afterPages[0] = curAfter;
            capacity = n;
            return;
        }
        if (pageCount == keysPages.length) {
            int nextOuter = pageCount * 2;
            keysPages = Arrays.copyOf(keysPages, nextOuter);
            beforePages = Arrays.copyOf(beforePages, nextOuter);
            afterPages = Arrays.copyOf(afterPages, nextOuter);
        }
        curKeys = new long[PAGE_SIZE];
        curBefore = new int[PAGE_SIZE];
        curAfter = new int[PAGE_SIZE];
        keysPages[pageCount] = curKeys;
        beforePages[pageCount] = curBefore;
        afterPages[pageCount] = curAfter;
        pageCount++;
        capacity += PAGE_SIZE;
    }

    /**
     * One entry per position (first before, last after) and the palette they index: for a bulk undo or redo. A log
     * without repeats is that already, and is handed out as it is; the arrays are shared, read the first {@code size}.
     */
    synchronized Snapshot snapshot() {
        Block[] pal = Arrays.copyOf(palette, paletteSize);
        if (distinct == size) return new Snapshot(keysPages, beforePages, afterPages, pageCount, size, pal);
        return fold(pal);
    }

    synchronized List<SectionEntry> sectionSnapshots() {
        if (sections.isEmpty()) return Collections.emptyList();
        return new ArrayList<SectionEntry>(sections.values());
    }

    synchronized int sectionCount() {
        return sections.size();
    }

    synchronized int estimatedSectionBytes() {
        int total = 0;
        for (SectionEntry e : sections.values()) {
            total += e.before.estimatedBytes() + e.after.estimatedBytes() + 48;
        }
        return total;
    }

    synchronized long estimatedMemoryBytes() {
        return (long) estimatedSectionBytes() + (long) capacity * 16L + (long) seen.size() * 560L;
    }

    static BlockChangeTable fromDecoded(List<SectionEntry> decodedSections,
                                        Block[] sparsePalette,
                                        long[] sparseKeys,
                                        int[] sparseBefore,
                                        int[] sparseAfter) {
        if (sparseKeys == null || sparseKeys.length == 0) {
            return fromDecodedPages(decodedSections, sparsePalette, null, null, null, 0, 0);
        }
        int total = sparseKeys.length;
        int pages = (total + PAGE_SIZE - 1) >>> PAGE_SHIFT;
        long[][] kp = new long[pages][];
        int[][] bp = new int[pages][];
        int[][] ap = new int[pages][];
        for (int p = 0; p < pages; p++) {
            int off = p << PAGE_SHIFT;
            int len = Math.min(PAGE_SIZE, total - off);
            if (p == 0 && pages == 1) {
                kp[0] = sparseKeys;
                bp[0] = sparseBefore;
                ap[0] = sparseAfter;
            } else {
                kp[p] = Arrays.copyOfRange(sparseKeys, off, off + len);
                bp[p] = Arrays.copyOfRange(sparseBefore, off, off + len);
                ap[p] = Arrays.copyOfRange(sparseAfter, off, off + len);
            }
        }
        return fromDecodedPages(decodedSections, sparsePalette, kp, bp, ap, pages, total);
    }

    static BlockChangeTable fromDecodedPages(List<SectionEntry> decodedSections,
                                             Block[] sparsePalette,
                                             long[][] kp,
                                             int[][] bp,
                                             int[][] ap,
                                             int pages,
                                             int total) {
        BlockChangeTable table = new BlockChangeTable();
        if (decodedSections != null) {
            for (SectionEntry entry : decodedSections) {
                long sectionKey = PackedPos.pack(entry.sectionX << 4, entry.sectionY << 4, entry.sectionZ << 4);
                table.sections.put(sectionKey, entry);
                table.sectionChangedTotal += entry.changedCount;
            }
        }
        if (total > 0) {
            table.keysPages = kp;
            table.beforePages = bp;
            table.afterPages = ap;
            table.pageCount = pages;
            int last = pages - 1;
            table.curKeys = kp[last];
            table.curBefore = bp[last];
            table.curAfter = ap[last];
            table.capacity = (last << PAGE_SHIFT) + table.curKeys.length;
            table.size = total;
            table.distinct = total;
            table.palette = sparsePalette != null && sparsePalette.length > 0 ? sparsePalette : new Block[8];
            table.paletteSize = sparsePalette != null ? sparsePalette.length : 0;
            for (int i = 0; i < table.paletteSize; i++) {
                Block b = table.palette[i];
                if (b != null) {
                    (b instanceof SimpleBlock ? table.paletteIds : table.paletteIdentities).put(b, i);
                }
            }
            for (int p = 0; p < pages; p++) {
                long[] pageKeys = kp[p];
                int len = p == last ? total - (p << PAGE_SHIFT) : PAGE_SIZE;
                for (int i = 0; i < len; i++) {
                    long packed = pageKeys[i];
                    long secKey = packed & SECTION_MASK;
                    if (secKey != table.seenSection) {
                        long[] bits = table.seen.get(secKey);
                        if (bits == null) {
                            bits = new long[64];
                            table.seen.put(secKey, bits);
                        }
                        table.seenSection = secKey;
                        table.seenBits = bits;
                    }
                    int local = (int) (((packed >>> 38) & 15) << 8 | (packed & 15) << 4 | ((packed >>> 12) & 15));
                    table.seenBits[local >>> 6] |= 1L << (local & 63);
                }
            }
        }
        return table;
    }

    /** What {@link #snapshot()} returns. */
    static final class Snapshot {
        final long[][] keysPages;
        final int[][] beforePages;
        final int[][] afterPages;
        final int pageCount;
        final int size;
        final Block[] palette;

        Snapshot(long[][] keysPages, int[][] beforePages, int[][] afterPages, int pageCount, int size, Block[] palette) {
            this.keysPages = keysPages;
            this.beforePages = beforePages;
            this.afterPages = afterPages;
            this.pageCount = pageCount;
            this.size = size;
            this.palette = palette;
        }

        long keyAt(int e) {
            return keysPages[e >>> PAGE_SHIFT][e & PAGE_MASK];
        }

        int beforeAt(int e) {
            return beforePages[e >>> PAGE_SHIFT][e & PAGE_MASK];
        }

        int afterAt(int e) {
            return afterPages[e >>> PAGE_SHIFT][e & PAGE_MASK];
        }

        int pageLength(int page) {
            int rem = size - (page << PAGE_SHIFT);
            return rem >= PAGE_SIZE ? PAGE_SIZE : rem;
        }

        BlockPos3i pos(int e) {
            long p = keyAt(e);
            return new BlockPos3i(PackedPos.unpackX(p), PackedPos.unpackY(p), PackedPos.unpackZ(p));
        }
    }

    /** One recorded whole-section transition together with its changed count and local bounding box. */
    static final class SectionEntry {
        final int sectionX;
        final int sectionY;
        final int sectionZ;
        final CompressedSection before;
        final CompressedSection after;
        final int changedCount;
        final int minLx, minLy, minLz;
        final int maxLx, maxLy, maxLz;

        private SectionEntry(int sectionX, int sectionY, int sectionZ,
                             CompressedSection before, CompressedSection after,
                             int changedCount,
                             int minLx, int minLy, int minLz,
                             int maxLx, int maxLy, int maxLz) {
            this.sectionX = sectionX;
            this.sectionY = sectionY;
            this.sectionZ = sectionZ;
            this.before = before;
            this.after = after;
            this.changedCount = changedCount;
            this.minLx = minLx;
            this.minLy = minLy;
            this.minLz = minLz;
            this.maxLx = maxLx;
            this.maxLy = maxLy;
            this.maxLz = maxLz;
        }

        static SectionEntry restore(int sx, int sy, int sz,
                                    CompressedSection before, CompressedSection after,
                                    int changedCount,
                                    int minLx, int minLy, int minLz,
                                    int maxLx, int maxLy, int maxLz) {
            return new SectionEntry(sx, sy, sz, before, after, changedCount,
                    minLx, minLy, minLz, maxLx, maxLy, maxLz);
        }

        static SectionEntry create(int sx, int sy, int sz, CompressedSection before, CompressedSection after) {
            if (before.isUniform() && after.isUniform()) {
                if (sameBlock(before.blockAtIndex(0), after.blockAtIndex(0))) {
                    return null;
                }
                return new SectionEntry(sx, sy, sz, before, after, 4096, 0, 0, 0, 15, 15, 15);
            }
            short[] bIdx = before.unpackIndicesOrNull();
            Block[] bPal = before.palette();
            short[] aIdx = after.unpackIndicesOrNull();
            Block[] aPal = after.palette();
            int count = 0;
            int minX = 16, minY = 16, minZ = 16;
            int maxX = -1, maxY = -1, maxZ = -1;
            int idx = 0;
            for (int ly = 0; ly < 16; ly++) {
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        Block b = bIdx == null ? bPal[0] : bPal[bIdx[idx] & 0xFFFF];
                        Block a = aIdx == null ? aPal[0] : aPal[aIdx[idx] & 0xFFFF];
                        idx++;
                        if (!sameBlock(b, a)) {
                            count++;
                            if (lx < minX) minX = lx;
                            if (ly < minY) minY = ly;
                            if (lz < minZ) minZ = lz;
                            if (lx > maxX) maxX = lx;
                            if (ly > maxY) maxY = ly;
                            if (lz > maxZ) maxZ = lz;
                        }
                    }
                }
            }
            if (count == 0) {
                return null;
            }
            return new SectionEntry(sx, sy, sz, before, after, count, minX, minY, minZ, maxX, maxY, maxZ);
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
            for (int p = 0; p < pageCount; p++) {
                long[] pk = keysPages[p];
                int[] pb = beforePages[p];
                int[] pa = afterPages[p];
                int len = p == pageCount - 1 ? size - (p << PAGE_SHIFT) : PAGE_SIZE;
                for (int i = 0; i < len; i++) {
                    long key = pk[i];
                    int u = find(index, k, key, mask);
                    if (u < 0) {
                        k[n] = key;
                        b[n] = pb[i];
                        a[n] = pa[i];
                        put(index, key, n, mask);
                        n++;
                    } else {
                        a[u] = pa[i];
                    }
                }
            }
            folded = new Snapshot(new long[][]{ k }, new int[][]{ b }, new int[][]{ a }, 1, n, pal);
            foldedIndex = index;
        }
        return new Snapshot(folded.keysPages, folded.beforePages, folded.afterPages, folded.pageCount, folded.size, pal);
    }

    @Override
    public synchronized int size() {
        return distinct + sectionChangedTotal;
    }

    @Override
    public synchronized boolean isEmpty() {
        return distinct == 0 && sectionChangedTotal == 0;
    }

    @Override
    public synchronized ChangeSetImpl.BlockChange get(Object key) {
        if (!(key instanceof BlockPos3i)) return null;
        BlockPos3i p = (BlockPos3i) key;
        long packed = PackedPos.pack(p.getX(), p.getY(), p.getZ());
        if (!sections.isEmpty()) {
            SectionEntry sec = sections.get(packed & SECTION_MASK);
            if (sec != null) {
                int lx = p.getX() & 15, ly = p.getY() & 15, lz = p.getZ() & 15;
                Block b = sec.before.blockAt(lx, ly, lz);
                Block a = sec.after.blockAt(lx, ly, lz);
                return sameBlock(b, a) ? null : new ChangeSetImpl.BlockChange(b, a);
            }
        }
        if (distinct == 0) return null;
        fold(palette);
        int u = find(foldedIndex, folded.keysPages[0], packed, foldedIndex.length - 1);
        return u < 0 ? null : new ChangeSetImpl.BlockChange(palette[folded.beforePages[0][u]], palette[folded.afterPages[0][u]]);
    }

    @Override
    public boolean containsKey(Object key) {
        return get(key) != null;
    }

    @Override
    public void forEach(BiConsumer<? super BlockPos3i, ? super ChangeSetImpl.BlockChange> action) {
        if (action == null) throw new NullPointerException("action");
        Snapshot s;
        List<SectionEntry> secList;
        synchronized (this) {
            s = snapshot();
            secList = sectionSnapshots();
        }
        for (int e = 0; e < s.size; e++) {
            action.accept(s.pos(e), new ChangeSetImpl.BlockChange(s.palette[s.beforeAt(e)], s.palette[s.afterAt(e)]));
        }
        for (SectionEntry sec : secList) {
            int bx = sec.sectionX << 4, by = sec.sectionY << 4, bz = sec.sectionZ << 4;
            short[] bIdx = sec.before.unpackIndicesOrNull();
            Block[] bPal = sec.before.palette();
            short[] aIdx = sec.after.unpackIndicesOrNull();
            Block[] aPal = sec.after.palette();
            int idx = 0;
            for (int ly = 0; ly < 16; ly++) {
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        Block b = bIdx == null ? bPal[0] : bPal[bIdx[idx] & 0xFFFF];
                        Block a = aIdx == null ? aPal[0] : aPal[aIdx[idx] & 0xFFFF];
                        idx++;
                        if (!sameBlock(b, a)) {
                            action.accept(new BlockPos3i(bx + lx, by + ly, bz + lz), new ChangeSetImpl.BlockChange(b, a));
                        }
                    }
                }
            }
        }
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
                final Snapshot s;
                final List<SectionEntry> secList;
                synchronized (BlockChangeTable.this) {
                    s = snapshot();
                    secList = sectionSnapshots();
                }
                return new SectionHybridIterator(s, secList);
            }
        };
    }

    private static final class SectionHybridIterator implements Iterator<Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange>> {
        private final Snapshot snapshot;
        private final List<SectionEntry> secList;
        private int cellIndex = 0;
        private int secIndex = -1;
        private int localIndex = CompressedSection.SECTION_SIZE;
        private short[] bIdx;
        private Block[] bPal;
        private short[] aIdx;
        private Block[] aPal;
        private Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange> nextSectionEntry;

        SectionHybridIterator(Snapshot snapshot, List<SectionEntry> secList) {
            this.snapshot = snapshot;
            this.secList = secList;
            if (cellIndex >= snapshot.size) {
                advanceSectionEntry();
            }
        }

        @Override
        public boolean hasNext() {
            return cellIndex < snapshot.size || nextSectionEntry != null;
        }

        @Override
        public Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange> next() {
            if (cellIndex < snapshot.size) {
                int e = cellIndex++;
                Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange> out = new SimpleImmutableEntry<BlockPos3i, ChangeSetImpl.BlockChange>(
                    snapshot.pos(e), new ChangeSetImpl.BlockChange(snapshot.palette[snapshot.beforeAt(e)], snapshot.palette[snapshot.afterAt(e)]));
                if (cellIndex >= snapshot.size) {
                    advanceSectionEntry();
                }
                return out;
            }
            if (nextSectionEntry == null) {
                throw new NoSuchElementException();
            }
            Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange> out = nextSectionEntry;
            advanceSectionEntry();
            return out;
        }

        private void advanceSectionEntry() {
            nextSectionEntry = null;
            while (true) {
                if (localIndex >= CompressedSection.SECTION_SIZE) {
                    secIndex++;
                    if (secIndex >= secList.size()) {
                        return;
                    }
                    SectionEntry sec = secList.get(secIndex);
                    bIdx = sec.before.unpackIndicesOrNull();
                    bPal = sec.before.palette();
                    aIdx = sec.after.unpackIndicesOrNull();
                    aPal = sec.after.palette();
                    localIndex = 0;
                }
                int idx = localIndex++;
                Block b = bIdx == null ? bPal[0] : bPal[bIdx[idx] & 0xFFFF];
                Block a = aIdx == null ? aPal[0] : aPal[aIdx[idx] & 0xFFFF];
                if (!sameBlock(b, a)) {
                    SectionEntry sec = secList.get(secIndex);
                    int ly = (idx >>> 8) & 15;
                    int lz = (idx >>> 4) & 15;
                    int lx = idx & 15;
                    BlockPos3i pos = new BlockPos3i((sec.sectionX << 4) + lx, (sec.sectionY << 4) + ly, (sec.sectionZ << 4) + lz);
                    nextSectionEntry = new SimpleImmutableEntry<BlockPos3i, ChangeSetImpl.BlockChange>(
                        pos, new ChangeSetImpl.BlockChange(b, a));
                    return;
                }
            }
        }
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
        if (size == 0 && sections.isEmpty()) return null;
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (int p = 0; p < pageCount; p++) {
            long[] pk = keysPages[p];
            int len = p == pageCount - 1 ? size - (p << PAGE_SHIFT) : PAGE_SIZE;
            for (int i = 0; i < len; i++) {
                long key = pk[i];
                int x = PackedPos.unpackX(key), y = PackedPos.unpackY(key), z = PackedPos.unpackZ(key);
                if (x < b[0]) b[0] = x;
                if (y < b[1]) b[1] = y;
                if (z < b[2]) b[2] = z;
                if (x > b[3]) b[3] = x;
                if (y > b[4]) b[4] = y;
                if (z > b[5]) b[5] = z;
            }
        }
        for (SectionEntry sec : sections.values()) {
            int bx = sec.sectionX << 4, by = sec.sectionY << 4, bz = sec.sectionZ << 4;
            if (bx + sec.minLx < b[0]) b[0] = bx + sec.minLx;
            if (by + sec.minLy < b[1]) b[1] = by + sec.minLy;
            if (bz + sec.minLz < b[2]) b[2] = bz + sec.minLz;
            if (bx + sec.maxLx > b[3]) b[3] = bx + sec.maxLx;
            if (by + sec.maxLy > b[4]) b[4] = by + sec.maxLy;
            if (bz + sec.maxLz > b[5]) b[5] = bz + sec.maxLz;
        }
        return b;
    }
}
