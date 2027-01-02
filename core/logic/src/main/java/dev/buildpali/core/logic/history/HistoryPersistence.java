package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.history.HistoryServiceImpl.Node;
import dev.buildpali.core.logic.history.HistoryServiceImpl.SourceHistory;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Manages MEMORY, HYBRID, and DISK persistence, eviction limits, and background file I/O for {@link HistoryServiceImpl}.
 * <p>Parts: storage configuration and disk loading · age and disk-budget pruning · memory eviction policy ·
 * asynchronous step and manifest writer
 */
final class HistoryPersistence {

    private final Map<String, SourceHistory> histories;
    private final Object crossLock;
    private final AtomicLong orderCounter;
    private final Logger logger;
    private final Consumer<SourceHistory> pruneOldBranches;
    private final OthersReach reach;

    private final AtomicLong fileSequence = new AtomicLong(0L);
    private volatile HistoryStorageMode storageMode = HistoryStorageMode.MEMORY;
    private volatile HistoryStore store;
    private volatile long maxDiskBytes = Long.MAX_VALUE;
    private volatile long maxAgeMillis = Long.MAX_VALUE;
    private volatile int maxInMemoryEntries;
    private volatile long maxInMemoryBytes;
    private volatile ExecutorService spillExecutor;
    /** The lists are being written for the last time: none leaves it to one asked for later. */
    private volatile boolean closing;

    HistoryPersistence(Map<String, SourceHistory> histories,
                       Object crossLock,
                       AtomicLong orderCounter,
                       Logger logger,
                       Consumer<SourceHistory> pruneOldBranches,
                       OthersReach reach) {
        this.histories = histories;
        this.crossLock = crossLock;
        this.orderCounter = orderCounter;
        this.logger = logger;
        this.pruneOldBranches = pruneOldBranches;
        this.reach = reach;
    }

    HistoryStorageMode storageMode() {
        return storageMode;
    }

    void setDiskLimits(long maxBytes, long maxAgeMillis) {
        this.maxDiskBytes = Math.max(1L, maxBytes);
        this.maxAgeMillis = Math.max(1L, maxAgeMillis);
        if (store != null) onWriter(this::forgetPastLimits);
    }

    void configureStorage(HistoryStorageMode mode,
                          Path diskDir,
                          int maxInMemoryEntries,
                          long maxInMemoryBytes) {
        this.storageMode = mode != null ? mode : HistoryStorageMode.MEMORY;
        HistoryStore was = this.store;
        if (diskDir == null) this.store = null;
        else if (was == null || !was.dir().equals(diskDir)) this.store = new HistoryStore(diskDir);
        this.maxInMemoryEntries = Math.max(1, maxInMemoryEntries);
        this.maxInMemoryBytes = Math.max(1024L, maxInMemoryBytes);
        for (SourceHistory h : histories.values()) {
            h.change(() -> {
                enforceStoragePolicy(h);
                return false;
            });
        }
    }

    int load() {
        HistoryStore from = store;
        if (from == null || storageMode == HistoryStorageMode.MEMORY) return 0;
        synchronized (crossLock) {
            for (HistoryStore.Saved saved : from.load()) {
                SourceHistory h = new SourceHistory(saved.sourceId);
                Map<Long, Node> bySeq = new HashMap<Long, Node>();
                bySeq.put(0L, h.root);
                for (HistoryStore.Step s : saved.steps) {
                    Node parent = bySeq.getOrDefault(s.parent, h.root);
                    DiskBackedChangeSet kept = new DiskBackedChangeSet(s, saved.sourceId, from.stepFile(saved.sourceId, s.seq, s.id));
                    Node n = new Node(kept, parent);
                    n.stored = kept;
                    n.seq = s.seq;
                    n.order = s.order;
                    n.beforeAt = s.beforeAt;
                    parent.children.add(n);
                    reach.add(saved.sourceId, null, s.bounds);
                    bySeq.put(s.seq, n);
                    orderCounter.accumulateAndGet(s.order, Math::max);
                    fileSequence.accumulateAndGet(s.seq, Math::max);
                }
                h.cursor = bySeq.getOrDefault(saved.cursor, h.root);
                pruneOldBranches.accept(h);
                histories.put(saved.sourceId, h);
            }
        }
        forgetPastLimits();
        int steps = 0;
        for (SourceHistory h : histories.values()) steps += collectAllNodes(h.root).size();
        return steps;
    }

    void close() {
        synchronized (crossLock) {   // after an undo that runs: it moves its list's place and what others' steps give back
            closing = true;
            for (SourceHistory h : histories.values()) saveListSoon(h);
        }
        shutdown();
        closing = false;
        histories.clear();
        reach.clear();
        store = null;
    }

    void shutdown() {
        ExecutorService exec = this.spillExecutor;
        if (exec != null) {
            exec.shutdown();
            try {
                if (!exec.awaitTermination(60L, TimeUnit.SECONDS)) {
                    logger.error("The undo history was still being written after a minute: its newest steps are lost");
                }
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            // only now: a second writer beside this one could put an older list over a newer
            this.spillExecutor = null;
        }
    }

    void forgetSource(final String sourceId) {
        final HistoryStore from = store;
        if (from != null) onWriter(new Runnable() {
            @Override
            public void run() {
                from.forget(sourceId);
            }
        });
    }

    /**
     * Forgets the source's first edit: the edits made after it now start at the root. Other branches from before it go
     * with it, since the state they start from can't be reached again. Of undone edits alone, the oldest branch goes.
     */
    static void forgetOldest(SourceHistory h) {
        if (h.cursor == h.root) {
            if (!h.root.children.isEmpty()) deleteSubtreeFiles(h.root.children.remove(0));
            h.redoBranchIndex = -1;
            return;
        }
        Node oldest = h.cursor;
        while (oldest.parent != h.root) oldest = oldest.parent;
        for (Node branch : h.root.children) {
            if (branch != oldest) deleteSubtreeFiles(branch);
        }
        h.root.children.clear();
        deleteFile(oldest);
        for (Node next : oldest.children) {
            next.parent = h.root;
            h.root.children.add(next);
        }
        if (h.cursor == oldest) h.cursor = h.root;
    }

    /** Forgets steps older than the age limit, then the oldest of all until the rest fit the disk limit. */
    void forgetPastLimits() {
        synchronized (crossLock) {   // an undo looks at other sources' steps under it
            long now = System.currentTimeMillis();
            long total = 0L;
            for (SourceHistory h : histories.values()) {
                synchronized (h.lock) {
                    for (Node n; (n = firstOf(h)) != null && now - newestIn(h, n) > maxAgeMillis; ) {
                        forgetOldest(h);
                        saveListSoon(h);
                    }
                    for (Node n : collectAllNodes(h.root)) total += n.stored == null ? 0L : n.stored.bytes();
                }
            }
            long newest = 0L;   // of all: it always stays
            for (SourceHistory h : histories.values()) {
                synchronized (h.lock) {
                    for (Node n : collectAllNodes(h.root)) newest = Math.max(newest, n.order);
                }
            }
            while (total > maxDiskBytes) {
                SourceHistory from = null;
                long oldest = newest;
                for (SourceHistory h : histories.values()) {
                    synchronized (h.lock) {
                        Node n = firstOf(h);
                        if (n != null && n.order < oldest) {
                            oldest = n.order;
                            from = h;
                        }
                    }
                }
                if (from == null) return;
                synchronized (from.lock) {
                    for (Node n : collectAllNodes(from.root)) total -= n.stored == null ? 0L : n.stored.bytes();
                    forgetOldest(from);
                    for (Node n : collectAllNodes(from.root)) total += n.stored == null ? 0L : n.stored.bytes();
                    saveListSoon(from);
                }
            }
        }
    }

    /** The edit {@link #forgetOldest} takes away; null when there is none. */
    private static Node firstOf(SourceHistory h) {
        if (h.cursor == h.root) return h.root.children.isEmpty() ? null : h.root.children.get(0);
        Node n = h.cursor;
        while (n.parent != h.root) n = n.parent;
        return n;
    }

    /** When the edits {@link #forgetOldest} takes away were made: of an undone branch, its newest. */
    private static long newestIn(SourceHistory h, Node first) {
        if (h.cursor != h.root) return first.changeSet.getTimestampMillis();
        long newest = 0L;
        for (Node n : collectAllNodes(first)) newest = Math.max(newest, n.changeSet.getTimestampMillis());
        return newest;
    }

    /** Hands every edit not stored yet to the writer thread, then lets go of the ones memory has no room for. */
    void enforceStoragePolicy(SourceHistory h) {
        HistoryStorageMode mode = this.storageMode;
        HistoryStore to = this.store;
        if (mode == HistoryStorageMode.MEMORY || to == null) {
            return;
        }
        // written on the history thread: the edit ends without waiting for the file, and undo reads the
        // in-memory copy until the write is done
        for (Node n : collectAllNodes(h.root)) {
            if (n.stored == null && BinaryChangeSetCodec.supports(n.changeSet)) writeSoon(to, h.id, n);
            if (mode == HistoryStorageMode.DISK && n.stored != null) n.changeSet = n.stored;
        }
        saveListSoon(h);
        if (mode == HistoryStorageMode.DISK) return;

        // HYBRID: count in-memory nodes and evict oldest/farthest-from-cursor nodes asynchronously.
        List<Node> inMemory = new ArrayList<Node>();
        long totalBytes = 0L;
        collectInMemoryNodesPreOrder(h.root, inMemory);
        for (Node n : inMemory) {
            totalBytes += estimateChangeSetBytes(n.changeSet);
        }
        if (inMemory.size() <= maxInMemoryEntries && totalBytes <= maxInMemoryBytes) {
            return;
        }

        // Put cursor last so active step stays in RAM unless even it alone breaks the byte budget.
        int cursorIdx = -1;
        for (int i = 0; i < inMemory.size(); i++) {
            if (inMemory.get(i) == h.cursor) {
                cursorIdx = i;
                break;
            }
        }
        if (cursorIdx >= 0 && cursorIdx < inMemory.size() - 1) {
            Node c = inMemory.remove(cursorIdx);
            inMemory.add(c);
        }

        int remainingCount = inMemory.size();
        for (int i = 0; i < inMemory.size(); i++) {
            if (remainingCount <= maxInMemoryEntries && totalBytes <= maxInMemoryBytes) {
                break;
            }
            Node candidate = inMemory.get(i);
            long entryBytes = estimateChangeSetBytes(candidate.changeSet);
            if (candidate.stored != null) candidate.changeSet = candidate.stored;
            remainingCount--;
            totalBytes -= entryBytes;
        }
    }

    private void writeSoon(HistoryStore to, String sourceId, Node node) {
        final ChangeSet raw = node.changeSet;
        node.seq = fileSequence.incrementAndGet();
        final Path file = to.stepFile(sourceId, node.seq, raw.getId());
        final CompletableFuture<Void> future = new CompletableFuture<Void>();
        final DiskBackedChangeSet handle = new DiskBackedChangeSet(
                raw.getId(), raw.getDescription(), raw.getSourceId(),
                raw.getTimestampMillis(), raw.size(), HistoryServiceImpl.boundsOf(raw), file, raw, future);
        node.stored = handle;
        onWriter(new Runnable() {
            @Override
            public void run() {
                long bytes = 0L;
                try {
                    if (!handle.isDeleted()) {
                        BinaryChangeSetCodec.write(file, raw);
                        bytes = Files.size(file);
                    }
                } catch (Throwable t) {
                    logger.error("Failed to write undo step {} to {}; it is kept in memory and lost at a restart", raw.getId(), file, t);
                } finally {
                    handle.completeWrite(bytes);
                    if (handle.isDeleted()) handle.deleteFiles();
                    future.complete(null);
                }
            }
        });
    }

    /** Writes the lists an undo or redo of {@code h} changed: its own, and those whose steps now have another before. */
    void saveListsSoon(SourceHistory h) {
        saveListSoon(h);
        for (SourceHistory other : histories.values()) {
            if (other == h) continue;
            synchronized (other.lock) {
                for (Node n = other.cursor; n != other.root; n = n.parent) {
                    if (n.beforeAtChanged) {
                        saveListSoon(other);
                        break;
                    }
                }
            }
        }
    }

    /** Writes the source's list after the steps already waiting: it names only the ones that are whole on disk. */
    void saveListSoon(final SourceHistory h) {
        final HistoryStore to = this.store;
        if (to == null || storageMode == HistoryStorageMode.MEMORY) return;
        final long asked;
        synchronized (h.lock) {
            asked = ++h.listsAsked;
        }
        onWriter(new Runnable() {
            @Override
            public void run() {
                HistoryStore.Saved list = new HistoryStore.Saved();
                Map<Path, Map<BlockPos3i, Block>> befores = new LinkedHashMap<Path, Map<BlockPos3i, Block>>();
                synchronized (h.lock) {
                    if (histories.get(h.id) != h) return;   // cleared meanwhile
                    long now = System.currentTimeMillis();
                    if (!closing && asked != h.listsAsked && now - h.listWrittenAt < 1000L) return;
                    h.listWrittenAt = now;
                    list.sourceId = h.id;
                    for (Node n : h.root.children) listSteps(n, 0L, list, befores);
                    Node at = h.cursor;
                    while (at != h.root && !isWritten(at)) at = at.parent;
                    list.cursor = at.seq;
                }
                try {
                    for (Map.Entry<Path, Map<BlockPos3i, Block>> b : befores.entrySet()) {
                        HistoryStore.saveBefore(b.getKey(), b.getValue());
                    }
                    to.save(list);
                } catch (IOException e) {
                    logger.error("Could not write the list of {}'s undo steps: the newest are lost at a restart", h.id, e);
                }
                forgetPastLimits();
            }
        });
    }

    private static boolean isWritten(Node n) {
        return n.stored != null && n.stored.bytes() > 0;
    }

    private static void listSteps(Node n, long parent, HistoryStore.Saved list, Map<Path, Map<BlockPos3i, Block>> befores) {
        long next = parent;
        if (isWritten(n)) {
            HistoryStore.Step s = new HistoryStore.Step();
            s.seq = next = n.seq;
            s.parent = parent;
            s.order = n.order;
            s.time = n.stored.getTimestampMillis();
            s.bytes = n.stored.bytes();
            s.size = n.stored.size();
            s.bounds = n.stored.bounds();
            s.id = n.stored.getId();
            s.description = n.stored.getDescription();
            s.file = n.stored.diskFile().getFileName().toString();
            list.steps.add(s);
            if (n.beforeAtChanged) {
                befores.put(n.stored.diskFile(), new HashMap<BlockPos3i, Block>(n.beforeAt));
                n.beforeAtChanged = false;
            }
        }
        for (Node child : n.children) listSteps(child, next, list, befores);
    }

    private void onWriter(final Runnable work) {
        try {
            getOrCreateSpillExecutor().execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        work.run();
                    } catch (RuntimeException e) {
                        logger.error("Could not keep the undo history", e);
                    }
                }
            });
        } catch (RejectedExecutionException closed) {
            // the history closes and every list has been asked for already: an undo that just ended has nothing to add
            logger.debug("A write came after the history was closed");
        }
    }

    private ExecutorService getOrCreateSpillExecutor() {
        ExecutorService exec = this.spillExecutor;
        if (exec != null) {
            return exec;
        }
        synchronized (this) {
            if (this.spillExecutor == null) {
                this.spillExecutor = Executors.newSingleThreadExecutor(new ThreadFactory() {
                    @Override
                    public Thread newThread(Runnable r) {
                        Thread t = new Thread(r, "buildpali-history-io");
                        t.setDaemon(true);
                        return t;
                    }
                });
            }
            return this.spillExecutor;
        }
    }

    static List<Node> collectAllNodes(Node root) {
        List<Node> out = new ArrayList<Node>();
        collectAllNodesRec(root, out);
        return out;
    }

    private static void collectAllNodesRec(Node n, List<Node> out) {
        if (n.changeSet != null) {
            out.add(n);
        }
        for (Node child : n.children) {
            collectAllNodesRec(child, out);
        }
    }

    private static void collectInMemoryNodesPreOrder(Node n, List<Node> out) {
        if (n.changeSet != null && !(n.changeSet instanceof DiskBackedChangeSet)
                && BinaryChangeSetCodec.supports(n.changeSet)) {
            out.add(n);
        }
        for (Node child : n.children) {
            collectInMemoryNodesPreOrder(child, out);
        }
    }

    static void deleteSubtreeFiles(Node node) {
        if (node == null) return;
        deleteFile(node);
        for (Node child : node.children) {
            deleteSubtreeFiles(child);
        }
    }

    static void deleteFile(Node node) {
        if (node.stored != null) node.stored.deleteFileQuietly();
    }

    static long estimateChangeSetBytes(ChangeSet cs) {
        if (cs instanceof ChangeSetImpl) {
            return ((ChangeSetImpl) cs).estimatedMemoryBytes();
        }
        if (cs instanceof CompoundChangeSet) {
            return ((CompoundChangeSet) cs).estimatedMemoryBytes();
        }
        return cs == null ? 0L : 256L + 64L * cs.size();
    }
}
