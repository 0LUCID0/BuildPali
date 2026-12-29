package dev.buildpali.core.logic.history;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.annotations.SPI;
import dev.buildpali.api.history.BranchHistoryService;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditEvents;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.blockentity.BlockEntityWriteScope;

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
        /** The edit before this one; the virtual root once that one is forgotten. */
        Node parent;
        final List<Node> children = new ArrayList<>(2);
        final long timestamp = System.currentTimeMillis();
        /** Where this edit stands among every source's edits; a redo makes it the newest. */
        long order = ORDER.incrementAndGet();
        /**
         * Cells whose before is no longer the one recorded: an older edit of another source that was undone under it,
         * or another source's edit it was redone over. Null when none (the usual case).
         */
        Map<BlockPos3i, Block> beforeAt;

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
        /** Cells the last undo left to other sources, or the last redo wrote over. */
        int lastAcrossOthers;
    }

    // ── Fields ────────────────────────────────────────────────────────────
    private final Map<String, SourceHistory> histories = new ConcurrentHashMap<>();
    private static final AtomicLong ORDER = new AtomicLong();
    /** One undo or redo at a time looks across sources (each source's own lock is taken inside it). */
    private final Object crossLock = new Object();
    private volatile int maxDepth;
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

    /** How many edits each source can undo; the ones past it are forgotten now, oldest first. */
    public void setMaxDepth(int maxHistorySize) {
        if (maxHistorySize < 1) throw new IllegalArgumentException("maxHistorySize must be >= 1");
        this.maxDepth = maxHistorySize;
        for (SourceHistory h : histories.values()) {
            synchronized (h.lock) {
                pruneOldBranches(h);
            }
        }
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
            Node newNode = new Node(changeSet, h.cursor);
            h.cursor.children.add(newNode);
            h.cursor = newNode;
            h.redoBranchIndex = -1;
            pruneOldBranches(h);
            enforceStoragePolicy(h);
            if (DEBUG) LOGGER.debug("record: depth=" + currentDepth(h));
        }
        stepAdded(sourceId);
    }

    /** {@code sourceId} has one more edit to undo: a recorded one, or a compound that has ended. */
    protected void stepAdded(String sourceId) {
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
                return;
            }
            Node newNode = new Node(toCommit, h.cursor);
            h.cursor.children.add(newNode);
            h.cursor = newNode;
            h.redoBranchIndex = -1;
            pruneOldBranches(h);
            enforceStoragePolicy(h);
            if (DEBUG) LOGGER.debug("endCompound: depth=" + currentDepth(h) + ", items=" + session.items.size());
        }
        stepAdded(sourceId);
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
        int done = 0;
        synchronized (crossLock) { synchronized (h.lock) {
            h.lastAcrossOthers = 0;
            while (done < times && h.cursor != h.root && h.cursor.changeSet != null) {
                try {
                    h.lastAcrossOthers += undoKeepingOthers(sourceId, h.cursor, world);
                } catch (InputException unreadable) {
                    if (done == 0) throw unreadable;
                    break;   // those before it are undone; the next undo says why this one is not
                }
                h.cursor = h.cursor.parent;
                h.redoBranchIndex = -1;
                done++;
            }
        } }
        // the undo is over when its blocks are in the world, not when they're queued for it; outside the locks: the
        // server thread, which puts them there, may be waiting for one (a history list, an edit being recorded)
        if (done > 0) world.flush();
        return done;
    }

    /**
     * Undoes {@code n} as if it had never been made: a cell another source changed after it keeps that change, and that
     * change's own undo then puts back what was there before {@code n}.
     */
    private int undoKeepingOthers(String sourceId, Node n, WorldAccess world) {
        // nobody else edited since (the usual case): the plain revert, without reading the edit's cells twice
        List<Node> later = laterByOthers(sourceId, n);
        List<ChangeSetImpl> leaves = later.isEmpty() && n.beforeAt == null ? null : leavesOrNull(n.changeSet);
        Map<BlockPos3i, Node> newer = leaves == null ? Collections.<BlockPos3i, Node>emptyMap() : newerByOthers(later, leaves);
        if (leaves == null || (newer.isEmpty() && n.beforeAt == null)) {
            n.changeSet.revert(world);
            return 0;
        }
        for (Map.Entry<BlockPos3i, Node> e : newer.entrySet()) {
            Node over = e.getValue();
            if (over.beforeAt == null) over.beforeAt = new HashMap<>();
            over.beforeAt.put(e.getKey(), beforeOf(n, leaves, e.getKey()));
        }
        Block air = SimpleBlock.of("minecraft:air");
        BlockEntityWriteScope.restoring(() -> {
            for (int i = leaves.size() - 1; i >= 0; i--) {
                WorldAccess there = leaves.get(i).worldOf(world);
                leaves.get(i).getBlockChangesInternal().forEach((p, ch) -> {
                    if (newer.containsKey(p)) return;
                    Block b = n.beforeAt != null ? n.beforeAt.get(p) : null;
                    if (b == null) b = ch.getBefore();
                    there.setBlock(p, b != null ? b : air);
                });
            }
            return null;
        });
        for (int i = leaves.size() - 1; i >= 0; i--) {
            List<ChangeSetImpl.EntityChange> ents = leaves.get(i).getEntityChangesInternal();
            for (int k = ents.size() - 1; k >= 0; k--) ents.get(k).revert(leaves.get(i).worldOf(world));
        }
        return newer.size();
    }

    /**
     * Redoes {@code n} as a new edit made now: it writes over cells another source changed since, remembers what they
     * held so its next undo puts them back, and becomes the newest edit.
     */
    private int redoAsNewest(String sourceId, Node n, WorldAccess world) {
        List<Node> later = laterByOthers(sourceId, n);
        List<ChangeSetImpl> leaves = later.isEmpty() ? null : leavesOrNull(n.changeSet);
        int over = 0;
        if (leaves != null) {
            Map<BlockPos3i, Node> newer = newerByOthers(later, leaves);
            if (!newer.isEmpty()) {
                if (n.beforeAt == null) n.beforeAt = new HashMap<>();
                WorldAccess there = leaves.get(0).worldOf(world);
                for (BlockPos3i p : newer.keySet()) n.beforeAt.put(p, there.getBlock(p));
                over = newer.size();
            }
        }
        n.changeSet.apply(world);
        n.order = ORDER.incrementAndGet();
        return over;
    }

    /**
     * How many cells the source's last undo left because another source changed them later, or its last redo wrote
     * over because another source changed them since.
     */
    public int lastAcrossOthers(String sourceId) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return 0;
        synchronized (h.lock) {
            return h.lastAcrossOthers;
        }
    }

    /** What a rollback of one source writes: each cell's block, how many entries it takes back, how many cells it left. */
    public static final class RollbackPlan {
        public final Map<BlockPos3i, Block> writes = new LinkedHashMap<>();
        public int entries;
        public int kept;
    }

    /**
     * Takes back {@code sourceId}'s edits still in the world, made from {@code since} to before {@code until} (ms),
     * as if they had never been made, on the cells {@code where} takes ({@code mayTouch} may skip a whole edit). A
     * cell another source changed after the last of them keeps that change; one another source changed between them
     * gets that change back; any other gets what it held before the first of them. Nothing is written here. Only edits
     * made in {@code worldName} (null: any) count, the world the caller writes the plan into.
     */
    public RollbackPlan rollbackPlan(String worldName, String sourceId, long since, long until,
                                     java.util.function.Predicate<BlockPos3i> where,
                                     java.util.function.Predicate<ChangeSet> mayTouch) {
        RollbackPlan plan = new RollbackPlan();
        SourceHistory h = histories.get(sourceId);
        if (h == null) return plan;
        synchronized (crossLock) {
            List<Node> mine = new ArrayList<>();
            synchronized (h.lock) {
                for (Node n = h.cursor; n != null && n != h.root && n.changeSet != null; n = n.parent) {
                    long t = n.changeSet.getTimestampMillis();
                    if (t < since) break;
                    if (t >= until || (mayTouch != null && !mayTouch.test(n.changeSet))) continue;
                    mine.add(n);
                }
            }
            if (mine.isEmpty()) return plan;
            Collections.reverse(mine);   // oldest first
            // per cell: the first entry's before, and the first and last entry orders that touched it
            Map<BlockPos3i, Block> firstBefore = new LinkedHashMap<>();
            Map<BlockPos3i, long[]> span = new HashMap<>();
            for (Node n : mine) {
                List<ChangeSetImpl> leaves = leavesOrNull(n.changeSet);
                if (leaves == null) continue;
                boolean[] touched = {false};
                for (ChangeSetImpl leaf : leaves) {
                    if (!leaf.isIn(worldName)) continue;
                    leaf.getBlockChangesInternal().forEach((p, ch) -> {
                        if (!where.test(p)) return;
                        touched[0] = true;
                        long[] sp = span.get(p);
                        if (sp == null) {
                            span.put(p, new long[]{n.order, n.order});
                            firstBefore.put(p, beforeOf(n, leaves, p));
                        } else {
                            sp[1] = n.order;
                        }
                    });
                }
                if (touched[0]) plan.entries++;
            }
            if (span.isEmpty()) return plan;
            // other sources' edits still in the world, newer than the first entry: per cell, the last one after the
            // last entry (the cell stays theirs), else the last one between the entries (its block comes back)
            Map<BlockPos3i, Block> between = new HashMap<>();
            Set<BlockPos3i> keep = new HashSet<>();
            long first = mine.get(0).order;
            List<Node> later = new ArrayList<>();
            for (Map.Entry<String, SourceHistory> e : histories.entrySet()) {
                if (e.getKey().equals(sourceId)) continue;
                SourceHistory other = e.getValue();
                synchronized (other.lock) {
                    for (Node x = other.cursor; x != null && x != other.root && x.order > first; x = x.parent) {
                        if (x.changeSet != null) later.add(x);
                    }
                }
            }
            later.sort(Comparator.comparingLong(x -> x.order));
            for (Node x : later) {
                List<ChangeSetImpl> xs = leavesOrNull(x.changeSet);
                if (xs == null) continue;
                for (ChangeSetImpl leaf : xs) {
                    if (!leaf.isIn(worldName)) continue;
                    leaf.getBlockChangesInternal().forEach((p, ch) -> {
                        long[] sp = span.get(p);
                        if (sp == null || x.order < sp[0]) return;
                        if (x.order > sp[1]) keep.add(p);
                        else between.put(p, ch.getAfter());
                    });
                }
            }
            Block air = SimpleBlock.of("minecraft:air");
            for (Map.Entry<BlockPos3i, Block> e : firstBefore.entrySet()) {
                BlockPos3i p = e.getKey();
                if (keep.contains(p)) {
                    plan.kept++;
                    continue;
                }
                Block b = between.containsKey(p) ? between.get(p) : e.getValue();
                plan.writes.put(p, b != null ? b : air);
            }
            return plan;
        }
    }

    /** What {@code n} found at {@code p}: its override, else the first before its parts recorded there. */
    private static Block beforeOf(Node n, List<ChangeSetImpl> leaves, BlockPos3i p) {
        if (n.beforeAt != null && n.beforeAt.containsKey(p)) return n.beforeAt.get(p);
        for (ChangeSetImpl leaf : leaves) {
            ChangeSetImpl.BlockChange ch = leaf.getBlockChangesInternal().get(p);
            if (ch != null) return ch.getBefore();
        }
        return null;
    }

    /**
     * The cells of {@code n} that another source's edit, still in the world and newer than {@code n}, also changed,
     * each with the oldest such edit. Usually none: nobody else edited there since.
     */
    private Map<BlockPos3i, Node> newerByOthers(List<Node> later, List<ChangeSetImpl> leaves) {
        if (later.isEmpty()) return Collections.emptyMap();
        int[] box = boundsOf(leaves);
        Map<BlockPos3i, Node> found = new HashMap<>();
        for (Node x : later) {
            List<ChangeSetImpl> xs = leavesOrNull(x.changeSet);
            if (xs == null) continue;
            for (ChangeSetImpl leaf : xs) {
                if (!overlaps(box, leaf) || !leaf.isIn(leaves.get(0).getWorldName())) continue;
                leaf.getBlockChangesInternal().forEach((p, ch) -> {
                    if (found.containsKey(p)) return;
                    for (ChangeSetImpl mine : leaves) {
                        if (mine.getBlockChangesInternal().get(p) != null) {
                            found.put(p, x);
                            return;
                        }
                    }
                });
            }
        }
        return found;
    }

    /** Other sources' edits still in the world and newer than {@code n}, oldest first. */
    private List<Node> laterByOthers(String sourceId, Node n) {
        List<Node> later = new ArrayList<>();
        for (Map.Entry<String, SourceHistory> e : histories.entrySet()) {
            if (e.getKey().equals(sourceId)) continue;
            SourceHistory other = e.getValue();
            synchronized (other.lock) {
                // a parent is always older than its child (a redo goes down the path), so stop at the first older one
                for (Node x = other.cursor; x != null && x != other.root && x.order > n.order; x = x.parent) {
                    if (x.changeSet != null) later.add(x);
                }
            }
        }
        later.sort(Comparator.comparingLong(x -> x.order));
        return later;
    }

    /** The plain change sets {@code cs} is made of, in the order they were applied; null if one is of another kind. */
    private static List<ChangeSetImpl> leavesOrNull(ChangeSet cs) {
        List<ChangeSetImpl> out = new ArrayList<>();
        Deque<ChangeSet> todo = new ArrayDeque<>();
        todo.push(cs);
        while (!todo.isEmpty()) {
            ChangeSet c = todo.pop();
            if (c instanceof DiskBackedChangeSet) {
                try {
                    c = ((DiskBackedChangeSet) c).materialize();
                } catch (InputException unreadable) {
                    return null;   // another player's broken file must not stop this undo; one's own throws at the revert
                }
            }
            if (c instanceof CompoundChangeSet) {
                List<ChangeSet> kids = ((CompoundChangeSet) c).getChildren();
                for (int i = kids.size() - 1; i >= 0; i--) todo.push(kids.get(i));
            } else if (c instanceof ChangeSetImpl) {
                out.add((ChangeSetImpl) c);
            } else {
                return null;
            }
        }
        return out;
    }

    private static int[] boundsOf(List<ChangeSetImpl> leaves) {
        int[] box = null;
        for (ChangeSetImpl leaf : leaves) {
            dev.buildpali.api.region.Region r = leaf.getAffectedRegion();
            BlockPos3i lo = r.getMinimumPoint(), hi = r.getMaximumPoint();
            if (box == null) box = new int[]{lo.getX(), lo.getY(), lo.getZ(), hi.getX(), hi.getY(), hi.getZ()};
            else {
                box[0] = Math.min(box[0], lo.getX()); box[1] = Math.min(box[1], lo.getY()); box[2] = Math.min(box[2], lo.getZ());
                box[3] = Math.max(box[3], hi.getX()); box[4] = Math.max(box[4], hi.getY()); box[5] = Math.max(box[5], hi.getZ());
            }
        }
        return box;
    }

    private static boolean overlaps(int[] box, ChangeSetImpl leaf) {
        if (box == null) return false;
        dev.buildpali.api.region.Region r = leaf.getAffectedRegion();
        BlockPos3i lo = r.getMinimumPoint(), hi = r.getMaximumPoint();
        return lo.getX() <= box[3] && hi.getX() >= box[0] && lo.getY() <= box[4] && hi.getY() >= box[1]
            && lo.getZ() <= box[5] && hi.getZ() >= box[2];
    }

    @Override
    public int redo(String sourceId, int times, WorldAccess world) {
        Objects.requireNonNull(sourceId);
        Objects.requireNonNull(world);
        SourceHistory h = histories.get(sourceId);
        if (h == null) return 0;
        int done = 0;
        synchronized (crossLock) { synchronized (h.lock) {
            h.lastAcrossOthers = 0;
            while (done < times) {
                Node next = pickRedoChild(h);
                if (next == null) break;
                try {
                    h.lastAcrossOthers += redoAsNewest(sourceId, next, world);
                } catch (InputException unreadable) {
                    if (done == 0) throw unreadable;
                    break;
                }
                h.cursor = next;
                h.redoBranchIndex = -1;
                done++;
            }
        } }
        if (done > 0) world.flush();   // outside the locks, as in undo
        return done;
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
     * Forgets the oldest edits past {@code maxDepth}, one at a time: the edits made after the forgotten one now start
     * at the root. Other branches from before it go with it, since the state they start from can't be reached again.
     */
    private void pruneOldBranches(SourceHistory h) {
        for (int over = currentDepth(h) - maxDepth; over > 0; over--) {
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
        }
    }

    private void enforceStoragePolicy(SourceHistory h) {
        HistoryStorageMode mode = this.storageMode;
        if (mode == HistoryStorageMode.MEMORY || diskDir == null) {
            return;
        }
        if (mode == HistoryStorageMode.DISK) {
            // written on the history thread: the edit ends without waiting for the file, and undo reads the
            // in-memory copy until the write is done
            for (Node n : collectAllNodes(h.root)) {
                spillNodeAsync(n);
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
        deleteFile(node);
        for (Node child : node.children) {
            deleteSubtreeFiles(child);
        }
    }

    private static void deleteFile(Node node) {
        if (node.changeSet instanceof DiskBackedChangeSet) {
            ((DiskBackedChangeSet) node.changeSet).deleteFileQuietly();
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
