package dev.buildpali.core.logic.history;

import dev.buildpali.api.annotations.SPI;
import dev.buildpali.api.history.BranchHistoryService;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditEvents;
import dev.buildpali.api.io.WorldAccess;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.HashSet;
import java.util.Set;

/**
 * Tree-based undo/redo history supporting branching and configurable MEMORY, HYBRID, or DISK persistence.
 *
 * <p>Parts: storage configuration and disk spillover · record/compound/undo/redo lifecycle · branch navigation
 *
 * <p>Linear behaviour (compatible with old HistoryService callers):
 * <ul>
 *   <li>{@code record} always moves the cursor forward.</li>
 *   <li>{@code undo} moves cursor to the parent.</li>
 *   <li>{@code redo} moves cursor to the most recently visited child.</li>
 * </ul>
 *
 * <p>Branch behaviour (via BranchHistoryService):
 * <ul>
 *   <li>When {@code record} is called while the cursor is NOT at a leaf
 *       (i.e. undo was performed then new edits made), a new sibling branch
 *       is created alongside the existing redo chain.</li>
 *   <li>{@code switchBranch} lets the user choose which child to follow next.</li>
 * </ul>
 */
@SPI
public class HistoryServiceImpl implements BranchHistoryService {

    // ── Tree node ──────────────────────────────────────────────────────────
    private static final class Node {
        ChangeSet changeSet;  // null only for the virtual root; swapped to DiskBackedChangeSet on spill under lock
        final Node parent;
        final List<Node> children = new ArrayList<>(2);
        final long timestamp = System.currentTimeMillis();

        Node(ChangeSet cs, Node parent) {
            this.changeSet = cs;
            this.parent    = parent;
        }

        /** Depth of subtree rooted here (1 = leaf). */
        int subtreeSize() {
            if (children.isEmpty()) return 1;
            int s = 1;
            for (Node c : children) s += c.subtreeSize();
            return s;
        }
    }

    // ── Per-source tree state ──────────────────────────────────────────────
    private static final class CompoundSession {
        final String description;
        final List<ChangeSet> items = new ArrayList<>();

        CompoundSession(String description) {
            this.description = description;
        }
    }

    private static final class SourceHistory {
        final Node root = new Node(null, null);   // virtual root
        Node cursor = root;                       // current position
        /** Among cursor's children, which one will redo() follow? */
        int redoBranchIndex = -1;                 // -1 = follow last-added child
        final Deque<CompoundSession> activeCompounds = new ArrayDeque<>();
        final Object lock = new Object();
    }

    // ── Fields ────────────────────────────────────────────────────────────
    private final Map<String, SourceHistory> histories = new ConcurrentHashMap<>();
    private final int maxDepth;
    private final AtomicLong fileSequence = new AtomicLong(0L);
    private volatile HistoryStorageMode storageMode;
    private volatile Path diskDir;
    private volatile int maxInMemoryEntries;
    private volatile long maxInMemoryBytes;
    private volatile ExecutorService spillExecutor;

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-history");
    private static final boolean DEBUG =
            Boolean.parseBoolean(System.getProperty("buildpali.history.debug", "false"));

    public HistoryServiceImpl(int maxHistorySize) {
        this(maxHistorySize, HistoryStorageMode.MEMORY, null, maxHistorySize, Long.MAX_VALUE);
    }

    public HistoryServiceImpl(int maxHistorySize,
                              HistoryStorageMode mode,
                              Path diskDir,
                              int maxInMemoryEntries,
                              long maxInMemoryBytes) {
        if (maxHistorySize < 1) throw new IllegalArgumentException("maxHistorySize must be >= 1");
        this.maxDepth = maxHistorySize;
        configureStorage(mode, diskDir, maxInMemoryEntries, maxInMemoryBytes);
    }

    /** Updates persistence mode, directory, and in-memory caps, enforcing limits on existing entries. */
    public void configureStorage(HistoryStorageMode mode,
                                 Path diskDir,
                                 int maxInMemoryEntries,
                                 long maxInMemoryBytes) {
        this.storageMode = mode != null ? mode : HistoryStorageMode.MEMORY;
        this.diskDir = diskDir;
        this.maxInMemoryEntries = Math.max(1, maxInMemoryEntries);
        this.maxInMemoryBytes = Math.max(1024L, maxInMemoryBytes);
        for (SourceHistory h : histories.values()) {
            synchronized (h.lock) {
                enforceStoragePolicy(h);
            }
        }
    }

    /** Flushes pending async disk spills and stops the background writer thread. */
    public void shutdown() {
        ExecutorService exec = this.spillExecutor;
        this.spillExecutor = null;
        if (exec != null) {
            exec.shutdown();
            try {
                exec.awaitTermination(5L, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
    }

    HistoryStorageMode storageMode() {
        return storageMode;
    }

    private SourceHistory historyFor(String sourceId) {
        return histories.computeIfAbsent(sourceId, id -> new SourceHistory());
    }

    // ── HistoryService interface ───────────────────────────────────────────

    @Override
    public void record(String sourceId, ChangeSet changeSet) {
        Objects.requireNonNull(sourceId);
        Objects.requireNonNull(changeSet);
        SourceHistory h = historyFor(sourceId);
        EditEvents.finished(sourceId, changeSet.getId(), EditEvents.Status.RECORDED, changeSet.size());
        synchronized (h.lock) {
            if (!h.activeCompounds.isEmpty()) {
                h.activeCompounds.peek().items.add(changeSet);
                return;
            }
            Node newNode = new Node(prepareForStorage(changeSet), h.cursor);
            h.cursor.children.add(newNode);
            h.cursor = newNode;
            h.redoBranchIndex = -1;
            pruneOldBranches(h);
            enforceStoragePolicy(h);
            if (DEBUG) LOGGER.debug("record: depth=" + currentDepth(h));
        }
    }

    @Override
    public void startCompound(String sourceId, String description) {
        Objects.requireNonNull(sourceId);
        SourceHistory h = historyFor(sourceId);
        synchronized (h.lock) {
            h.activeCompounds.push(new CompoundSession(description != null ? description : "Compound"));
        }
    }

    @Override
    public void endCompound(String sourceId) {
        Objects.requireNonNull(sourceId);
        SourceHistory h = histories.get(sourceId);
        if (h == null) return;
        synchronized (h.lock) {
            if (h.activeCompounds.isEmpty()) return;
            CompoundSession session = h.activeCompounds.pop();
            if (session.items.isEmpty()) return;

            ChangeSet toCommit;
            if (session.items.size() == 1) {
                toCommit = session.items.get(0);
            } else {
                toCommit = new CompoundChangeSet(session.description, sourceId, session.items);
            }

            if (!h.activeCompounds.isEmpty()) {
                h.activeCompounds.peek().items.add(toCommit);
            } else {
                Node newNode = new Node(prepareForStorage(toCommit), h.cursor);
                h.cursor.children.add(newNode);
                h.cursor = newNode;
                h.redoBranchIndex = -1;
                pruneOldBranches(h);
                enforceStoragePolicy(h);
                if (DEBUG) LOGGER.debug("endCompound: depth=" + currentDepth(h) + ", items=" + session.items.size());
            }
        }
    }

    @Override
    public void cancelCompound(String sourceId) {
        Objects.requireNonNull(sourceId);
        SourceHistory h = histories.get(sourceId);
        if (h == null) return;
        synchronized (h.lock) {
            if (!h.activeCompounds.isEmpty()) {
                h.activeCompounds.pop();
            }
        }
    }

    @Override
    public boolean isCompoundActive(String sourceId) {
        if (sourceId == null) return false;
        SourceHistory h = histories.get(sourceId);
        if (h == null) return false;
        synchronized (h.lock) {
            return !h.activeCompounds.isEmpty();
        }
    }

    @Override
    public int undo(String sourceId, int times, WorldAccess world) {
        Objects.requireNonNull(sourceId);
        Objects.requireNonNull(world);
        SourceHistory h = histories.get(sourceId);
        if (h == null) return 0;
        synchronized (h.lock) {
            int done = 0;
            while (done < times && h.cursor != h.root && h.cursor.changeSet != null) {
                h.cursor.changeSet.revert(world);
                h.cursor = h.cursor.parent;
                h.redoBranchIndex = -1;
                done++;
            }
            // the undo is over when its blocks are in the world, not when they're queued for it
            if (done > 0) world.flush();
            return done;
        }
    }

    @Override
    public int redo(String sourceId, int times, WorldAccess world) {
        Objects.requireNonNull(sourceId);
        Objects.requireNonNull(world);
        SourceHistory h = histories.get(sourceId);
        if (h == null) return 0;
        synchronized (h.lock) {
            int done = 0;
            while (done < times) {
                Node next = pickRedoChild(h);
                if (next == null) break;
                next.changeSet.apply(world);
                h.cursor = next;
                h.redoBranchIndex = -1;
                done++;
            }
            if (done > 0) world.flush();
            return done;
        }
    }

    @Override
    public void clearHistory(String sourceId) {
        SourceHistory removed = histories.remove(sourceId);
        if (removed != null) {
            synchronized (removed.lock) {
                deleteSubtreeFiles(removed.root);
            }
        }
    }

    /** Clears all sources and deletes any spilled disk history files. */
    public void clearAll() {
        List<String> ids = new ArrayList<String>(histories.keySet());
        for (String id : ids) {
            clearHistory(id);
        }
    }

    @Override
    public List<ChangeSet> undoList(String sourceId, int max) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return Collections.emptyList();
        synchronized (h.lock) {
            List<ChangeSet> out = new ArrayList<>();
            for (Node n = h.cursor; n != null && n != h.root && n.changeSet != null && out.size() < max; n = n.parent) {
                out.add(n.changeSet);
            }
            return out;
        }
    }

    @Override
    public Set<String> sources() {
        return new HashSet<>(histories.keySet());
    }

    @Override
    public List<ChangeSet> redoList(String sourceId, int max) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return Collections.emptyList();
        synchronized (h.lock) {
            List<ChangeSet> out = new ArrayList<>();
            Node next = pickRedoChild(h);
            while (next != null && next.changeSet != null && out.size() < max) {
                out.add(next.changeSet);
                // past the first step redo follows the newest branch
                next = next.children.isEmpty() ? null : next.children.get(next.children.size() - 1);
            }
            return out;
        }
    }

    @Override
    public List<ChangeSet> popForUndo(String sourceId, int times) {
        Objects.requireNonNull(sourceId);
        SourceHistory h = histories.get(sourceId);
        if (h == null) return Collections.emptyList();
        synchronized (h.lock) {
            List<ChangeSet> result = new ArrayList<>();
            for (int i = 0; i < times; i++) {
                if (h.cursor == h.root || h.cursor.changeSet == null) break;
                result.add(h.cursor.changeSet);
                h.cursor = h.cursor.parent;
                h.redoBranchIndex = -1;
            }
            return result;
        }
    }

    @Override
    public List<ChangeSet> popForRedo(String sourceId, int times) {
        Objects.requireNonNull(sourceId);
        SourceHistory h = histories.get(sourceId);
        if (h == null) return Collections.emptyList();
        synchronized (h.lock) {
            List<ChangeSet> result = new ArrayList<>();
            for (int i = 0; i < times; i++) {
                Node next = pickRedoChild(h);
                if (next == null) break;
                result.add(next.changeSet);
                h.cursor = next;
                h.redoBranchIndex = -1;
            }
            return result;
        }
    }

    @Override
    public void pushToRedo(String sourceId, ChangeSet changeSet) {
        // For async ops: walk back one step so redo is available
        // (caller handles actual world state; we just maintain cursor)
        SourceHistory h = historyFor(sourceId);
        synchronized (h.lock) {
            // If cursor has no parent, nothing to do
            if (h.cursor.parent != null) {
                h.cursor = h.cursor.parent;
            }
        }
    }

    @Override
    public void pushToUndo(String sourceId, ChangeSet changeSet) {
        record(sourceId, changeSet);
    }

    // ── BranchHistoryService interface ────────────────────────────────────

    @Override
    public int branchCount(String sourceId) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return 0;
        synchronized (h.lock) {
            return h.cursor.children.size();
        }
    }

    @Override
    public List<BranchInfo> getBranches(String sourceId) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return Collections.emptyList();
        synchronized (h.lock) {
            List<BranchInfo> result = new ArrayList<>();
            List<Node> children = h.cursor.children;
            // List in reverse order (most recent first = index 0)
            for (int i = children.size() - 1; i >= 0; i--) {
                Node child = children.get(i);
                int idx  = children.size() - 1 - i;
                int size = child.subtreeSize();
                String summary = summarize(child);
                result.add(new BranchInfo(idx, size, summary));
            }
            return result;
        }
    }

    @Override
    public boolean switchBranch(String sourceId, int branchIndex) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return false;
        synchronized (h.lock) {
            List<Node> children = h.cursor.children;
            if (children.isEmpty()) return false;
            // Convert public index (0=newest) → internal list index
            int listIdx = children.size() - 1 - branchIndex;
            if (listIdx < 0 || listIdx >= children.size()) return false;
            h.redoBranchIndex = listIdx;
            return true;
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    /** Pick which child to move to on redo. */
    private static Node pickRedoChild(SourceHistory h) {
        if (h.cursor.children.isEmpty()) return null;
        int idx = h.redoBranchIndex;
        List<Node> children = h.cursor.children;
        if (idx < 0 || idx >= children.size()) {
            // Default: most recently added child (last in list)
            return children.get(children.size() - 1);
        }
        return children.get(idx);
    }

    /** Depth of cursor from root. */
    private static int currentDepth(SourceHistory h) {
        int d = 0;
        Node n = h.cursor;
        while (n.parent != null) { d++; n = n.parent; }
        return d;
    }

    /**
     * Remove old branches to stay within maxDepth.
     * Strategy: trim the oldest (first-added) child of root when depth exceeds limit.
     */
    private void pruneOldBranches(SourceHistory h) {
        while (currentDepth(h) > maxDepth) {
            // Remove oldest child of root
            if (!h.root.children.isEmpty()) {
                Node removed = h.root.children.remove(0);
                deleteSubtreeFiles(removed);
            } else {
                break;
            }
        }
    }

    private ChangeSet prepareForStorage(ChangeSet cs) {
        if (storageMode != HistoryStorageMode.DISK || diskDir == null || !BinaryChangeSetCodec.supports(cs)
                || cs instanceof DiskBackedChangeSet) {
            return cs;
        }
        Path file = nextDiskFile(cs.getSourceId(), cs.getId());
        try {
            BinaryChangeSetCodec.write(file, cs);
            return new DiskBackedChangeSet(cs.getId(), cs.getDescription(), cs.getSourceId(),
                    cs.getTimestampMillis(), cs.size(), boundsOf(cs), file, null, null);
        } catch (IOException e) {
            LOGGER.error("Failed to write DISK history {} to {}; keeping in memory", cs.getId(), file, e);
            return cs;
        }
    }

    private void enforceStoragePolicy(SourceHistory h) {
        HistoryStorageMode mode = this.storageMode;
        if (mode == HistoryStorageMode.MEMORY || diskDir == null) {
            return;
        }
        if (mode == HistoryStorageMode.DISK) {
            List<Node> all = collectAllNodes(h.root);
            for (Node n : all) {
                if (n.changeSet != null && !(n.changeSet instanceof DiskBackedChangeSet)
                        && BinaryChangeSetCodec.supports(n.changeSet)) {
                    n.changeSet = prepareForStorage(n.changeSet);
                }
            }
            return;
        }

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
            spillNodeAsync(candidate);
            remainingCount--;
            totalBytes -= entryBytes;
        }
    }

    private void spillNodeAsync(Node node) {
        ChangeSet raw = node.changeSet;
        if (raw == null || raw instanceof DiskBackedChangeSet || !BinaryChangeSetCodec.supports(raw)) {
            return;
        }
        final Path file = nextDiskFile(raw.getSourceId(), raw.getId());
        final CompletableFuture<Void> future = new CompletableFuture<Void>();
        final DiskBackedChangeSet handle = new DiskBackedChangeSet(
                raw.getId(), raw.getDescription(), raw.getSourceId(),
                raw.getTimestampMillis(), raw.size(), boundsOf(raw), file, raw, future);
        node.changeSet = handle;
        getOrCreateSpillExecutor().execute(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!handle.isDeleted()) {
                        BinaryChangeSetCodec.write(file, raw);
                    }
                    handle.completeWrite(true);
                } catch (Throwable t) {
                    LOGGER.error("Failed to spill HYBRID history {} to {}; keeping in memory",
                            raw.getId(), file, t);
                    handle.completeWrite(false);
                } finally {
                    future.complete(null);
                }
            }
        });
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

    private Path nextDiskFile(String sourceId, String changeId) {
        String safeSource = sanitizeFilename(sourceId);
        String safeId = sanitizeFilename(changeId);
        long seq = fileSequence.incrementAndGet();
        return diskDir.resolve(safeSource).resolve(seq + "_" + safeId + ".bph");
    }

    private static String sanitizeFilename(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "unknown";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                    || (ch >= '0' && ch <= '9') || ch == '-' || ch == '_') {
                sb.append(ch);
            } else {
                sb.append('_');
            }
        }
        return sb.toString();
    }

    private static List<Node> collectAllNodes(Node root) {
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

    private static void deleteSubtreeFiles(Node node) {
        if (node == null) return;
        if (node.changeSet instanceof DiskBackedChangeSet) {
            ((DiskBackedChangeSet) node.changeSet).deleteFileQuietly();
        }
        for (Node child : node.children) {
            deleteSubtreeFiles(child);
        }
    }

    static long estimateChangeSetBytes(ChangeSet cs) {
        if (cs instanceof ChangeSetImpl) {
            return ((ChangeSetImpl) cs).estimatedMemoryBytes();
        }
        if (cs instanceof CompoundChangeSet) {
            return ((CompoundChangeSet) cs).estimatedMemoryBytes();
        }
        return cs == null ? 0L : 256L;
    }

    static int[] boundsOf(ChangeSet cs) {
        if (cs instanceof ChangeSetImpl) {
            return ((ChangeSetImpl) cs).computeBoundsOrNull();
        }
        if (cs instanceof CompoundChangeSet) {
            return ((CompoundChangeSet) cs).computeBoundsOrNull();
        }
        return null;
    }

    /** One-line summary of a node for branch listing. */
    private static String summarize(Node n) {
        if (n == null || n.changeSet == null) return "(empty)";
        String desc = n.changeSet.toString();
        if (desc != null && desc.length() > 40) desc = desc.substring(0, 40) + "…";
        return desc != null ? desc : "(change)";
    }
}
