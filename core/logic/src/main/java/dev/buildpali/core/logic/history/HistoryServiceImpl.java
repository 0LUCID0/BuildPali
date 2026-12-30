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

import java.io.IOException;
import java.nio.file.Files;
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
 * <p>Parts: storage configuration, loading and limits · record/compound/undo/redo lifecycle · rollback across
 * sources · branch navigation · writing steps and their list in the background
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
        ChangeSet changeSet;  // null only for the virtual root; swapped to its stored handle on spill under lock
        /** The edit's file, once it was handed to the writer thread; null: kept in memory only. */
        DiskBackedChangeSet stored;
        /** The edit's number in its folder; 0 until it is stored. */
        long seq;
        /** The edit before this one; the virtual root once that one is forgotten. */
        Node parent;
        final List<Node> children = new ArrayList<>(2);
        /** Where this edit stands among every source's edits; a redo makes it the newest. */
        long order = ORDER.incrementAndGet();
        /**
         * Cells whose before is no longer the one recorded: an older edit of another source that was undone under it,
         * or another source's edit it was redone over. Null when none (the usual case).
         */
        Map<BlockPos3i, Block> beforeAt;
        /** {@link #beforeAt} changed since it was written. */
        boolean beforeAtChanged;
        /** An edit made after this one was skipped, its file broken: the world may not hold what this one left. */
        boolean underSkipped;

        Node(ChangeSet cs, Node parent) {
            this.changeSet = cs;
            this.parent    = parent;
        }

        void beforeWas(BlockPos3i p, Block b) {
            if (beforeAt == null) beforeAt = new HashMap<>();
            beforeAt.put(p, b);
            beforeAtChanged = true;
        }

        /** Whether its blocks are compared with the world before they are written: kept from before a restart, or under a skipped edit. */
        boolean isChecked() {
            return underSkipped || fromBefore();
        }

        boolean fromBefore() {
            return changeSet instanceof DiskBackedChangeSet && ((DiskBackedChangeSet) changeSet).isFromBefore();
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
        final String id;
        final Node root = new Node(null, null);   // virtual root
        Node cursor = root;                       // current position
        /** Among cursor's children, which one will redo() follow? */
        int redoBranchIndex = -1;                 // -1 = follow last-added child
        final Deque<CompoundSession> activeCompounds = new ArrayDeque<>();
        final Object lock = new Object();
        /** Cells the last undo left to other sources, or the last redo wrote over. */
        int lastAcrossOthers;
        /** Cells the last undo or redo left because they changed since a step from before the restart. */
        int lastChangedSince;
        /** Cells (and entities, biome cells) the last undo or redo changed. */
        int lastChanged;
        /** The edits the last undo or redo went past because their files are broken. */
        final List<String> lastSkipped = new ArrayList<>();
        /** Writes of the list asked for so far: one that finds a newer one waiting behind it leaves the work to that. */
        long listsAsked;
        long listWrittenAt;

        SourceHistory(String id) {
            this.id = id;
        }
    }

    // ── Fields ────────────────────────────────────────────────────────────
    private final Map<String, SourceHistory> histories = new ConcurrentHashMap<>();
    private static final AtomicLong ORDER = new AtomicLong();
    /** One undo or redo at a time looks across sources (each source's own lock is taken inside it). */
    private final Object crossLock = new Object();
    private volatile int maxDepth;
    private final AtomicLong fileSequence = new AtomicLong(0L);
    private volatile HistoryStorageMode storageMode;
    private volatile HistoryStore store;
    private volatile long maxDiskBytes = Long.MAX_VALUE;
    private volatile long maxAgeMillis = Long.MAX_VALUE;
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

    /** How much the kept steps may take on disk and how old they may get; past either the oldest are forgotten. */
    public void setDiskLimits(long maxBytes, long maxAgeMillis) {
        this.maxDiskBytes = Math.max(1L, maxBytes);
        this.maxAgeMillis = Math.max(1L, maxAgeMillis);
        if (store != null) onWriter(this::forgetPastLimits);
    }

    /**
     * Updates persistence mode, directory, and in-memory caps, enforcing limits on existing entries. Outside
     * {@code MEMORY} every step is written to {@code diskDir} (null: none yet) soon after it is made.
     */
    public void configureStorage(HistoryStorageMode mode,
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
            synchronized (h.lock) {
                enforceStoragePolicy(h);
            }
        }
    }

    /**
     * Takes up the steps kept in the folder: to call when a world is opened, before anybody edits.
     *
     * @return how many steps there are
     */
    public int load() {
        HistoryStore from = store;
        if (from == null || storageMode == HistoryStorageMode.MEMORY) return 0;
        synchronized (crossLock) {
            for (HistoryStore.Saved saved : from.load()) {
                SourceHistory h = new SourceHistory(saved.sourceId);
                Map<Long, Node> bySeq = new HashMap<>();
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
                    bySeq.put(s.seq, n);
                    ORDER.accumulateAndGet(s.order, Math::max);
                    fileSequence.accumulateAndGet(s.seq, Math::max);
                }
                h.cursor = bySeq.getOrDefault(saved.cursor, h.root);
                pruneOldBranches(h);
                histories.put(saved.sourceId, h);
            }
        }
        forgetPastLimits();
        int steps = 0;
        for (SourceHistory h : histories.values()) steps += collectAllNodes(h.root).size();
        return steps;
    }

    /** Finishes writing and forgets the steps in memory; the files stay for the next {@link #load}. */
    public void close() {
        for (SourceHistory h : histories.values()) saveListSoon(h);
        shutdown();
        histories.clear();
        store = null;
    }

    /** Finishes the writes that are waiting and stops the background writer thread. */
    public void shutdown() {
        ExecutorService exec = this.spillExecutor;
        this.spillExecutor = null;
        if (exec != null) {
            exec.shutdown();
            try {
                if (!exec.awaitTermination(60L, TimeUnit.SECONDS)) {
                    LOGGER.error("The undo history was still being written after a minute: its newest steps are lost");
                }
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
    }

    HistoryStorageMode storageMode() {
        return storageMode;
    }

    private SourceHistory historyFor(String sourceId) {
        return histories.computeIfAbsent(sourceId, SourceHistory::new);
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
        return undoChangeSets(sourceId, times, world).size();
    }

    /**
     * As in the interface; an edit whose file is broken is gone past (see {@link #lastSkipped}), and when there was
     * nothing but such edits that is an {@link InputException} naming them.
     */
    @Override
    public List<ChangeSet> undoChangeSets(String sourceId, int times, WorldAccess world) {
        Objects.requireNonNull(sourceId);
        Objects.requireNonNull(world);
        SourceHistory h = histories.get(sourceId);
        if (h == null) return Collections.emptyList();
        List<ChangeSet> done = new ArrayList<>();
        synchronized (crossLock) { synchronized (h.lock) {
            startCounting(h);
            for (int i = 0; i < times && h.cursor != h.root && h.cursor.changeSet != null; i++) {
                Node n = h.cursor;
                try {
                    h.lastAcrossOthers += undoKeepingOthers(sourceId, n, world);
                    done.add(n.changeSet);
                } catch (DiskBackedChangeSet.Unreadable broken) {
                    skip(h, n, broken);
                    for (Node under = n; under != h.root; under = under.parent) under.underSkipped = true;
                } catch (InputException refused) {
                    if (done.isEmpty() && h.lastSkipped.isEmpty()) throw refused;
                    break;   // those before it are undone; the next undo says why this one is not
                }
                h.cursor = n.parent;
                h.redoBranchIndex = -1;
            }
        } }
        finish(h, done.size(), world);
        return Collections.unmodifiableList(done);
    }

    private static void startCounting(SourceHistory h) {
        h.lastAcrossOthers = 0;
        h.lastChangedSince = 0;
        h.lastChanged = 0;
        h.lastSkipped.clear();
    }

    private static void skip(SourceHistory h, Node n, DiskBackedChangeSet.Unreadable broken) {
        String what = n.changeSet.getDescription();
        h.lastSkipped.add((what == null || what.isEmpty() ? "" : what + ", ") + broken.file);
    }

    /** After an undo or redo that moved the source over {@code done} edits and the skipped ones. */
    private void finish(SourceHistory h, int done, WorldAccess world) {
        List<String> skipped = lastSkipped(h.id);
        if (done == 0 && skipped.isEmpty()) return;
        saveListsSoon(h);
        // the undo is over when its blocks are in the world, not when they're queued for it; outside the locks: the
        // server thread, which puts them there, may be waiting for one (a history list, an edit being recorded)
        if (done > 0) world.flush();
        else throw new InputException("msg.history.skipped", "The saved history of these edits is broken, so they were skipped: " + skipped,
            "count", skipped.size(), "edits", String.join("; ", skipped));
    }

    /**
     * Undoes {@code n} as if it had never been made: a cell another source changed after it keeps that change, and that
     * change's own undo then puts back what was there before {@code n}.
     */
    private int undoKeepingOthers(String sourceId, Node n, WorldAccess world) {
        // nobody else edited since (the usual case): the plain revert, without reading the edit's cells twice
        List<Node> later = laterByOthers(sourceId, n);
        SourceHistory h = histories.get(sourceId);
        if (n.isChecked()) return undoChecked(sourceId, n, later, world);
        List<ChangeSetImpl> leaves = later.isEmpty() && n.beforeAt == null ? null : leavesOrNull(n.changeSet);
        Map<BlockPos3i, Node> newer = leaves == null ? Collections.<BlockPos3i, Node>emptyMap() : newerByOthers(later, leaves);
        if (leaves == null || (newer.isEmpty() && n.beforeAt == null)) {
            n.changeSet.revert(world);
            h.lastChanged += n.changeSet.size();
            return 0;
        }
        for (Map.Entry<BlockPos3i, Node> e : newer.entrySet()) e.getValue().beforeWas(e.getKey(), beforeOf(n, leaves, e.getKey()));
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
        h.lastChanged += Math.max(0, n.changeSet.size() - newer.size());
        return newer.size();
    }

    /** {@link #undoKeepingOthers} for a step that is checked: only on cells that still hold what it left. */
    private int undoChecked(String sourceId, Node n, List<Node> later, WorldAccess world) {
        List<ChangeSetImpl> leaves = new ArrayList<>();
        List<ChangeSet> others = new ArrayList<>();
        parts(n.changeSet, leaves, others);
        Map<BlockPos3i, Node> newer = leaves.isEmpty() ? Collections.<BlockPos3i, Node>emptyMap() : newerByOthers(later, leaves);
        for (Map.Entry<BlockPos3i, Node> e : newer.entrySet()) e.getValue().beforeWas(e.getKey(), beforeOf(n, leaves, e.getKey()));
        count(sourceId, CheckedSteps.write(leaves, world, true, n.beforeAt, newer.keySet()), others);
        for (int i = others.size() - 1; i >= 0; i--) others.get(i).revert(world);
        return newer.size();
    }

    private void count(String sourceId, int[] cells, List<ChangeSet> others) {
        SourceHistory h = histories.get(sourceId);
        h.lastChanged += cells[0];
        h.lastChangedSince += cells[1];
        for (ChangeSet other : others) h.lastChanged += other.size();
    }

    /**
     * Redoes {@code n} as a new edit made now: it writes over cells another source changed since, remembers what they
     * held so its next undo puts them back, and becomes the newest edit.
     */
    private int redoAsNewest(String sourceId, Node n, WorldAccess world) {
        if (n.isChecked()) {
            List<ChangeSetImpl> leaves = new ArrayList<>();
            List<ChangeSet> others = new ArrayList<>();
            parts(n.changeSet, leaves, others);
            count(sourceId, CheckedSteps.write(leaves, world, false, n.beforeAt, Collections.<BlockPos3i>emptySet()), others);
            for (ChangeSet other : others) other.apply(world);
            n.order = ORDER.incrementAndGet();
            return 0;
        }
        List<Node> later = laterByOthers(sourceId, n);
        List<ChangeSetImpl> leaves = later.isEmpty() ? null : leavesOrNull(n.changeSet);
        int over = 0;
        if (leaves != null) {
            Map<BlockPos3i, Node> newer = newerByOthers(later, leaves);
            if (!newer.isEmpty()) {
                WorldAccess there = leaves.get(0).worldOf(world);
                for (BlockPos3i p : newer.keySet()) n.beforeWas(p, there.getBlock(p));
                over = newer.size();
            }
        }
        n.changeSet.apply(world);
        histories.get(sourceId).lastChanged += n.changeSet.size();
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

    /** How many cells the source's last undo or redo left because they changed since a step from before the restart. */
    public int lastChangedSince(String sourceId) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return 0;
        synchronized (h.lock) {
            return h.lastChangedSince;
        }
    }

    /** How many cells the source's last undo or redo changed; an entity counts as one. */
    public int lastChanged(String sourceId) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return 0;
        synchronized (h.lock) {
            return h.lastChanged;
        }
    }

    /** The edits the source's last undo or redo went past because their files are broken: what each was, and its file. */
    public List<String> lastSkipped(String sourceId) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return Collections.emptyList();
        synchronized (h.lock) {
            return new ArrayList<>(h.lastSkipped);
        }
    }

    /** What a rollback of one source writes: each cell's block, how many entries it takes back, how many cells it left. */
    public static final class RollbackPlan {
        public final Map<BlockPos3i, Block> writes = new LinkedHashMap<>();
        /** Of {@link #writes}: what steps from before a restart left there, to be compared with the world first. */
        public final Map<BlockPos3i, Block> left = new HashMap<>();
        public int entries;
        public int kept;
    }

    /**
     * Takes the cells out of {@code writes} whose block in the world is no longer the one {@code left} says an edit from
     * before a restart left there; how many of them held something else than what is to be written too.
     */
    public static int dropChangedSince(Map<BlockPos3i, Block> writes, Map<BlockPos3i, Block> left,
                                       java.util.function.Function<BlockPos3i, Block> live) {
        int[] changed = {0};
        left.forEach((p, block) -> {
            if (!writes.containsKey(p)) return;
            Block now = live.apply(p);
            if (LiveBlocks.same(block, now)) return;
            if (!LiveBlocks.same(writes.remove(p), now)) changed[0]++;
        });
        return changed[0];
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
                        if (n.isChecked()) plan.left.put(p, ch.getAfter());
                        else plan.left.remove(p);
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

    /** The parts of {@code cs} in the order they were applied: the ones of blocks, and the others. */
    private static void parts(ChangeSet cs, List<ChangeSetImpl> leaves, List<ChangeSet> others) {
        if (cs instanceof DiskBackedChangeSet) cs = ((DiskBackedChangeSet) cs).materialize();
        if (cs instanceof CompoundChangeSet) {
            for (ChangeSet child : ((CompoundChangeSet) cs).getChildren()) parts(child, leaves, others);
        } else if (cs instanceof ChangeSetImpl) {
            leaves.add((ChangeSetImpl) cs);
            if (!((ChangeSetImpl) cs).getEntityChangesInternal().isEmpty()) others.add(((ChangeSetImpl) cs).entitiesOnly());
        } else {
            others.add(cs);
        }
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
            startCounting(h);
            for (int i = 0; i < times; i++) {
                Node next = pickRedoChild(h);
                if (next == null) break;
                try {
                    h.lastAcrossOthers += redoAsNewest(sourceId, next, world);
                    done++;
                } catch (DiskBackedChangeSet.Unreadable broken) {
                    skip(h, next, broken);
                } catch (InputException refused) {
                    if (done == 0 && h.lastSkipped.isEmpty()) throw refused;
                    break;
                }
                h.cursor = next;
                h.redoBranchIndex = -1;
            }
        } }
        finish(h, done, world);
        return done;
    }

    @Override
    public void clearHistory(String sourceId) {
        SourceHistory removed = histories.remove(sourceId);
        if (removed == null) return;
        synchronized (removed.lock) {
            deleteSubtreeFiles(removed.root);
        }
        HistoryStore from = store;
        if (from != null) onWriter(() -> from.forget(sourceId));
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

    /** Forgets the oldest edits past {@code maxDepth}, one at a time. */
    private void pruneOldBranches(SourceHistory h) {
        for (int over = currentDepth(h) - maxDepth; over > 0; over--) forgetOldest(h);
    }

    /**
     * Forgets the source's first edit: the edits made after it now start at the root. Other branches from before it go
     * with it, since the state they start from can't be reached again. Of undone edits alone, the oldest branch goes.
     */
    private static void forgetOldest(SourceHistory h) {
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
    private void forgetPastLimits() {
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
    private void enforceStoragePolicy(SourceHistory h) {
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
                raw.getTimestampMillis(), raw.size(), boundsOf(raw), file, raw, future);
        node.stored = handle;
        onWriter(() -> {
            long bytes = 0L;
            try {
                if (!handle.isDeleted()) {
                    BinaryChangeSetCodec.write(file, raw);
                    bytes = Files.size(file);
                }
            } catch (Throwable t) {
                LOGGER.error("Failed to write undo step {} to {}; it is kept in memory and lost at a restart", raw.getId(), file, t);
            } finally {
                handle.completeWrite(bytes);
                if (handle.isDeleted()) handle.deleteFiles();
                future.complete(null);
            }
        });
    }

    /** Writes the lists an undo or redo of {@code h} changed: its own, and those whose steps now have another before. */
    private void saveListsSoon(SourceHistory h) {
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
    private void saveListSoon(SourceHistory h) {
        HistoryStore to = this.store;
        if (to == null || storageMode == HistoryStorageMode.MEMORY) return;
        final long asked;
        synchronized (h.lock) {
            asked = ++h.listsAsked;
        }
        onWriter(() -> {
            HistoryStore.Saved list = new HistoryStore.Saved();
            Map<Path, Map<BlockPos3i, Block>> befores = new LinkedHashMap<>();
            synchronized (h.lock) {
                if (histories.get(h.id) != h) return;   // cleared meanwhile
                long now = System.currentTimeMillis();
                if (asked != h.listsAsked && now - h.listWrittenAt < 1000L) return;
                h.listWrittenAt = now;
                list.sourceId = h.id;
                for (Node n : h.root.children) listSteps(n, 0L, list, befores);
                Node at = h.cursor;
                while (at != h.root && !isWritten(at)) at = at.parent;
                list.cursor = at.seq;
            }
            try {
                for (Map.Entry<Path, Map<BlockPos3i, Block>> b : befores.entrySet()) HistoryStore.saveBefore(b.getKey(), b.getValue());
                to.save(list);
            } catch (IOException e) {
                LOGGER.error("Could not write the list of {}'s undo steps: the newest are lost at a restart", h.id, e);
            }
            forgetPastLimits();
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
                befores.put(n.stored.diskFile(), new HashMap<>(n.beforeAt));
                n.beforeAtChanged = false;
            }
        }
        for (Node child : n.children) listSteps(child, next, list, befores);
    }

    private void onWriter(Runnable work) {
        getOrCreateSpillExecutor().execute(() -> {
            try {
                work.run();
            } catch (RuntimeException e) {
                LOGGER.error("Could not keep the undo history", e);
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

    /** The step's box (min x, y, z, max x, y, z), or null when it changed no blocks. */
    public static int[] boundsOf(ChangeSet cs) {
        if (cs instanceof DiskBackedChangeSet) {
            return ((DiskBackedChangeSet) cs).bounds();
        }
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
