package dev.buildpali.core.logic.edit.operation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Queues edited chunk section deltas and dispatches watched chunks closest-first, each once its light is done, within per-tick chunk and byte caps.
 */
public final class ChunkUpdatePacer {

    public interface ShortConsumer {
        void accept(short packedLocal);
    }

    /**
     * Tracks modified local cell indices ({@code 0..4095}) or whole-section replacement for one section.
     */
    public static final class SectionDelta {
        private static final int SMALL_CAP = 32;
        private static final int TOTAL_CELLS = 4096;

        private boolean full;
        private short[] small;
        private long[] bits;
        private int count;

        public void markFull() {
            full = true;
            small = null;
            bits = null;
            count = TOTAL_CELLS;
        }

        public void addLocal(short packedLocal) {
            if (packedLocal < 0 || packedLocal >= TOTAL_CELLS) {
                throw new IllegalArgumentException("Local section position out of range [0..4095]: " + packedLocal);
            }
            if (full) {
                return;
            }
            if (bits != null) {
                int word = packedLocal >>> 6;
                long bit = 1L << (packedLocal & 63);
                if ((bits[word] & bit) == 0L) {
                    bits[word] |= bit;
                    count++;
                    if (count >= TOTAL_CELLS) {
                        markFull();
                    }
                }
                return;
            }
            if (small == null) {
                small = new short[8];
            }
            for (int i = 0; i < count; i++) {
                if (small[i] == packedLocal) {
                    return;
                }
            }
            if (count < SMALL_CAP) {
                if (count == small.length) {
                    small = Arrays.copyOf(small, Math.min(SMALL_CAP, small.length * 2));
                }
                small[count++] = packedLocal;
                return;
            }
            promoteToBits();
            int word = packedLocal >>> 6;
            long bit = 1L << (packedLocal & 63);
            if ((bits[word] & bit) == 0L) {
                bits[word] |= bit;
                count++;
            }
        }

        private void promoteToBits() {
            bits = new long[64];
            for (int i = 0; i < count; i++) {
                short s = small[i];
                bits[s >>> 6] |= (1L << (s & 63));
            }
            small = null;
        }

        /** Adds a changed cuboid using the packet's X/Z/Y packing, including any prior sparse changes. */
        public void addBox(int x0, int y0, int z0, int x1, int y1, int z1) {
            if ((x0 | y0 | z0) < 0 || x1 > 15 || y1 > 15 || z1 > 15 || x0 > x1 || y0 > y1 || z0 > z1) {
                throw new IllegalArgumentException("Expected ordered section-local bounds within 0..15");
            }
            if (full) return;
            int volume = (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1);
            if (volume == TOTAL_CELLS) {
                markFull();
                return;
            }
            long column = ((1L << (y1 - y0 + 1)) - 1) << y0;
            if (bits == null && count + volume > SMALL_CAP) promoteToBits();
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    int base = (x << 8) | (z << 4);
                    if (bits == null) {
                        for (int y = y0; y <= y1; y++) addLocal((short) (base | y));
                    } else {
                        int word = base >>> 6;
                        long mask = column << (base & 63);
                        count += Long.bitCount(mask & ~bits[word]);
                        bits[word] |= mask;
                    }
                }
            }
            if (count == TOTAL_CELLS) markFull();
        }

        public boolean isFull() {
            return full;
        }

        public int size() {
            return full ? TOTAL_CELLS : count;
        }

        public long estimatedBytes() {
            return ClientUpdateBudget.estimateSectionBytes(count, full);
        }

        public void forEachLocal(ShortConsumer consumer) {
            if (full) {
                for (int i = 0; i < TOTAL_CELLS; i++) {
                    consumer.accept((short) i);
                }
                return;
            }
            if (bits != null) {
                for (int word = 0; word < bits.length; word++) {
                    long w = bits[word];
                    while (w != 0L) {
                        int bit = Long.numberOfTrailingZeros(w);
                        consumer.accept((short) ((word << 6) | bit));
                        w &= (w - 1L);
                    }
                }
                return;
            }
            if (small != null) {
                for (int i = 0; i < count; i++) {
                    consumer.accept(small[i]);
                }
            }
        }
    }

    /**
     * Pending section deltas accumulated for one chunk coordinate.
     */
    public static final class PendingChunk {
        private final int cx;
        private final int cz;
        private final long chunkKey;
        private final long firstQueuedTick;
        private final Map<Integer, SectionDelta> sections = new LinkedHashMap<>();

        PendingChunk(int cx, int cz, long chunkKey, long firstQueuedTick) {
            this.cx = cx;
            this.cz = cz;
            this.chunkKey = chunkKey;
            this.firstQueuedTick = firstQueuedTick;
        }

        public int cx() { return cx; }
        public int cz() { return cz; }
        public long chunkKey() { return chunkKey; }
        public long firstQueuedTick() { return firstQueuedTick; }

        public Map<Integer, SectionDelta> sections() {
            return Collections.unmodifiableMap(sections);
        }

        public int sectionCount() {
            return sections.size();
        }

        public boolean shouldSendFullChunk() {
            int fullSections = 0;
            int totalCells = 0;
            for (SectionDelta delta : sections.values()) {
                if (delta.isFull()) {
                    fullSections++;
                    if (fullSections >= 2) {
                        return true;
                    }
                }
                totalCells += delta.size();
            }
            return sections.size() >= 2 && totalCells >= SectionDelta.TOTAL_CELLS;
        }

        public long estimatedBytes() {
            long total = 0L;
            for (SectionDelta delta : sections.values()) {
                total += delta.estimatedBytes();
            }
            if (shouldSendFullChunk()) {
                return Math.min(total, ClientUpdateBudget.FULL_CHUNK_PACKET_BYTES);
            }
            return total;
        }

        SectionDelta getOrCreateSection(int sectionIndex) {
            SectionDelta d = sections.get(sectionIndex);
            if (d == null) {
                d = new SectionDelta();
                sections.put(sectionIndex, d);
            }
            return d;
        }
    }

    public interface WatcherQuery {
        int watcherCount(int cx, int cz);
        long minSquaredChunkDistance(int cx, int cz);
    }

    /** Whether a chunk's light is still being computed, so sending it now would show the old light. */
    @FunctionalInterface
    public interface LightQuery {
        boolean pending(int cx, int cz);
    }

    public interface ChunkFlusher {
        void flush(PendingChunk chunk);
    }

    public static final class DrainResult {
        private final int chunksFlushed;
        private final int sectionsFlushed;
        private final long bytesEstimated;
        private final int chunksRemaining;

        DrainResult(int chunksFlushed, int sectionsFlushed, long bytesEstimated, int chunksRemaining) {
            this.chunksFlushed = chunksFlushed;
            this.sectionsFlushed = sectionsFlushed;
            this.bytesEstimated = bytesEstimated;
            this.chunksRemaining = chunksRemaining;
        }

        public int chunksFlushed() { return chunksFlushed; }
        public int sectionsFlushed() { return sectionsFlushed; }
        public long bytesEstimated() { return bytesEstimated; }
        public int chunksRemaining() { return chunksRemaining; }
    }

    private static final class RankedChunk {
        final PendingChunk chunk;
        final long minSqDist;
        final long estimatedBytes;

        RankedChunk(PendingChunk chunk, long minSqDist, long estimatedBytes) {
            this.chunk = chunk;
            this.minSqDist = minSqDist;
            this.estimatedBytes = estimatedBytes;
        }
    }

    private final Map<Long, PendingChunk> pending = new LinkedHashMap<>();

    private static long packChunkKey(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
    }

    private PendingChunk getOrCreateChunk(int cx, int cz, long currentTick) {
        long key = packChunkKey(cx, cz);
        PendingChunk chunk = pending.get(key);
        if (chunk == null) {
            chunk = new PendingChunk(cx, cz, key, currentTick);
            pending.put(key, chunk);
        }
        return chunk;
    }

    public synchronized void markSectionFull(int cx, int cz, int sectionIndex, long currentTick) {
        getOrCreateChunk(cx, cz, currentTick).getOrCreateSection(sectionIndex).markFull();
    }

    public synchronized void markSectionRangeFull(int cx, int cz, int minSectionIndex, int maxSectionIndex, long currentTick) {
        if (maxSectionIndex < minSectionIndex) {
            return;
        }
        PendingChunk chunk = getOrCreateChunk(cx, cz, currentTick);
        for (int si = minSectionIndex; si <= maxSectionIndex; si++) {
            chunk.getOrCreateSection(si).markFull();
        }
    }

    public synchronized SectionDelta acquireSectionDelta(int cx, int cz, int sectionIndex, long currentTick) {
        return getOrCreateChunk(cx, cz, currentTick).getOrCreateSection(sectionIndex);
    }

    public synchronized void markLocalBlock(int cx, int cz, int sectionIndex, short packedLocal, long currentTick) {
        getOrCreateChunk(cx, cz, currentTick).getOrCreateSection(sectionIndex).addLocal(packedLocal);
    }

    public synchronized int pendingChunkCount() {
        return pending.size();
    }

    public synchronized void clear() {
        pending.clear();
    }

    public DrainResult drainTick(long currentTick,
                                 LightQuery light,
                                 int maxChunksPerTick,
                                 int maxBytesPerTick,
                                 int maxLightWaitTicks,
                                 WatcherQuery watcherQuery,
                                 ChunkFlusher flusher) {
        int chunksCap = ClientUpdateBudget.clampChunks(maxChunksPerTick);
        int bytesCap = ClientUpdateBudget.clampBytes(maxBytesPerTick);
        int waitCap = Math.max(0, maxLightWaitTicks);

        List<PendingChunk> toFlush = new ArrayList<>();
        int sectionsFlushed = 0;
        long bytesEstimated = 0L;
        int remaining;

        synchronized (this) {
            if (pending.isEmpty()) {
                return new DrainResult(0, 0, 0L, 0);
            }
            List<RankedChunk> eligible = new ArrayList<>();
            Iterator<Map.Entry<Long, PendingChunk>> it = pending.entrySet().iterator();
            while (it.hasNext()) {
                PendingChunk pc = it.next().getValue();
                int watchers = watcherQuery.watcherCount(pc.cx, pc.cz);
                if (watchers <= 0) {
                    it.remove();
                    continue;
                }
                if ((currentTick - pc.firstQueuedTick) >= waitCap || !light.pending(pc.cx, pc.cz)) {
                    long dist = watcherQuery.minSquaredChunkDistance(pc.cx, pc.cz);
                    long estBytes = pc.estimatedBytes() * watchers;
                    eligible.add(new RankedChunk(pc, dist, estBytes));
                }
            }
            eligible.sort(new Comparator<RankedChunk>() {
                @Override
                public int compare(RankedChunk a, RankedChunk b) {
                    int c = Long.compare(a.minSqDist, b.minSqDist);
                    if (c != 0) return c;
                    c = Long.compare(a.chunk.firstQueuedTick, b.chunk.firstQueuedTick);
                    if (c != 0) return c;
                    return Long.compare(a.chunk.chunkKey, b.chunk.chunkKey);
                }
            });

            for (RankedChunk rc : eligible) {
                if (!toFlush.isEmpty()) {
                    if (toFlush.size() >= chunksCap) {
                        break;
                    }
                    if (bytesEstimated + rc.estimatedBytes > bytesCap) {
                        break;
                    }
                }
                pending.remove(rc.chunk.chunkKey);
                toFlush.add(rc.chunk);
                sectionsFlushed += rc.chunk.sectionCount();
                bytesEstimated += rc.estimatedBytes;
            }
            remaining = pending.size();
        }

        for (PendingChunk pc : toFlush) {
            flusher.flush(pc);
        }
        return new DrainResult(toFlush.size(), sectionsFlushed, bytesEstimated, remaining);
    }
}
