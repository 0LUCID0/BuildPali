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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.HashSet;
import java.util.Set;

/**
 * Tree-based undo/redo history supporting branching, cross-source rollback, and delegated persistence.
 *
 * <p>Parts: storage delegation · record/compound/undo/redo lifecycle · rollback across sources · branch navigation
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
    static final class Node {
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

    static final class SourceHistory {
        final String id;
        final Node root = new Node(null, null);   // virtual root
        Node cursor = root;                       // current position
        /** Among cursor's children, which one will redo() follow? */
        int redoBranchIndex = -1;                 // -1 = follow last-added child
        final Deque<CompoundSession> activeCompounds = new ArrayDeque<>();
        /** Held for the whole of an undo or redo (seconds, over millions of blocks): the server thread never waits for it, see {@link #read} and {@link #change}. */
        final Object lock = new Object();
        /** Guards the fields down to {@link #openCompounds}; held for moments only. Taken before {@link #lock}, or after it while {@link #shown} is set. */
        private final Object gate = new Object();
        /** What readers get while an undo or redo runs: the state before it. Null when none runs. */
        private Shown shown;
        /** Changes asked for while an undo or redo runs, in their order: made at its end, as if they had waited for it. */
        private final Deque<BooleanSupplier> waiting = new ArrayDeque<>();
        /** Compounds started and not ended, those in {@link #waiting} included. */
        private int openCompounds;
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

        /** {@code live} under the lock; while an undo or redo runs {@code before} of the state before it, without waiting. */
        <T> T read(Supplier<T> live, Function<Shown, T> before) {
            synchronized (gate) {
                if (shown != null) return before.apply(shown);
                synchronized (lock) {
                    return live.get();
                }
            }
        }

        /**
         * Changes the history: now, or at the end of the undo or redo that runs.
         *
         * @param work whether it added a step to undo
         * @return the same, if it was done now; {@link #move} tells it of the others
         */
        boolean change(BooleanSupplier work) {
            synchronized (gate) {
                if (shown != null) {
                    waiting.add(work);
                    return false;
                }
                synchronized (lock) {
                    return work.getAsBoolean();
                }
            }
        }

        /** Runs an undo or redo, then the changes that came meanwhile; {@code added}: how many steps those were. One at a time: under the cross lock. */
        void move(Runnable work, IntConsumer added) {
            synchronized (gate) {
                synchronized (lock) {
                    shown = new Shown(this);
                }
            }
            int steps = 0;
            synchronized (lock) {
                try {
                    work.run();
                } finally {
                    for (BooleanSupplier next; (next = nextWaiting()) != null; ) {
                        try {
                            if (next.getAsBoolean()) steps++;
                        } catch (RuntimeException e) {
                            LOGGER.error("An edit made during an undo could not be added to the history", e);
                        }
                    }
                    added.accept(steps);
                }
            }
        }

        void compoundOpened(int by) {
            synchronized (gate) {
                openCompounds = Math.max(0, openCompounds + by);
            }
        }

        boolean hasOpenCompound() {
            synchronized (gate) {
                return openCompounds > 0;
            }
        }

        private BooleanSupplier nextWaiting() {
            synchronized (gate) {
                BooleanSupplier next = waiting.poll();
                if (next == null) shown = null;
                return next;
            }
        }
    }

    /** A source's history as lists, without its lock: the steps themselves, no copy of their blocks. */
    private static final class Shown {
        final List<ChangeSet> undo, redo;
        final List<BranchInfo> branches;
        final int acrossOthers, changedSince, changed;
        final List<String> skipped;

        Shown(SourceHistory h) {
            undo = undoSteps(h, Integer.MAX_VALUE);
            redo = redoSteps(h, Integer.MAX_VALUE);
            branches = branches(h);
            acrossOthers = h.lastAcrossOthers;
            changedSince = h.lastChangedSince;
            changed = h.lastChanged;
            skipped = new ArrayList<>(h.lastSkipped);
        }
    }

    // ── Fields ────────────────────────────────────────────────────────────
    private final Map<String, SourceHistory> histories = new ConcurrentHashMap<>();
    private static final AtomicLong ORDER = new AtomicLong();
    /** One undo or redo at a time looks across sources (each source's own lock is taken inside it). */
    private final Object crossLock = new Object();
    private volatile int maxDepth;

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-history");
    private static final boolean DEBUG =
            Boolean.parseBoolean(System.getProperty("buildpali.history.debug", "false"));

    private final OthersReach reach = new OthersReach();

    private final HistoryPersistence persistence =
            new HistoryPersistence(histories, crossLock, ORDER, LOGGER, this::pruneOldBranches, reach);

    /** Where each source's steps lie, for an edit to ask whether others can come to its cells. */
    public OthersReach reach() {
        return reach;
    }

    /** {@code made} was stored at {@code n}: its box, already worked out for the file when there is one. */
    private void reaches(String sourceId, Node n, ChangeSet made) {
        reach.add(sourceId, worldOf(made), n.stored != null ? n.stored.bounds() : boundsOf(made));
    }

    /** The one world {@code cs} was made in; null when it does not say or has several. */
    private static String worldOf(ChangeSet cs) {
        if (cs instanceof ChangeSetImpl) return ((ChangeSetImpl) cs).getWorldName();
        if (!(cs instanceof CompoundChangeSet)) return null;
        String world = null;
        for (ChangeSet child : ((CompoundChangeSet) cs).getChildren()) {
            String its = worldOf(child);
            if (its == null || world != null && !world.equals(its)) return null;
            world = its;
        }
        return world;
    }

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
            h.change(() -> {
                pruneOldBranches(h);
                return false;
            });
        }
    }

    /** How much the kept steps may take on disk and how old they may get; past either the oldest are forgotten. */
    public void setDiskLimits(long maxBytes, long maxAgeMillis) {
        persistence.setDiskLimits(maxBytes, maxAgeMillis);
    }

    /**
     * Updates persistence mode, directory, and in-memory caps, enforcing limits on existing entries. Outside
     * {@code MEMORY} every step is written to {@code diskDir} (null: none yet) soon after it is made.
     */
    public void configureStorage(HistoryStorageMode mode,
                                 Path diskDir,
                                 int maxInMemoryEntries,
                                 long maxInMemoryBytes) {
        persistence.configureStorage(mode, diskDir, maxInMemoryEntries, maxInMemoryBytes);
    }

    /**
     * Takes up the steps kept in the folder: to call when a world is opened, before anybody edits.
     *
     * @return how many steps there are
     */
    public int load() {
        return persistence.load();
    }

    /** Finishes writing and forgets the steps in memory; the files stay for the next {@link #load}. */
    public void close() {
        persistence.close();
    }

    /** Finishes the writes that are waiting and stops the background writer thread. */
    public void shutdown() {
        persistence.shutdown();
    }

    HistoryStorageMode storageMode() {
        return persistence.storageMode();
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
        reach.opened(sourceId);   // until its box is known: it may have to wait for an undo
        boolean added = h.change(() -> {
            try {
                return addStep(h, changeSet);
            } finally {
                reach.closed(sourceId);
            }
        });
        if (added) stepAdded(sourceId);
    }

    /** Adds what was made as the newest step, or to the compound that is open; whether it is a step of its own. */
    private boolean addStep(SourceHistory h, ChangeSet changeSet) {
        if (!h.activeCompounds.isEmpty()) {
            h.activeCompounds.peek().items.add(changeSet);
            return false;
        }
        Node newNode = new Node(changeSet, h.cursor);
        h.cursor.children.add(newNode);
        h.cursor = newNode;
        h.redoBranchIndex = -1;
        pruneOldBranches(h);
        persistence.enforceStoragePolicy(h);
        reaches(h.id, newNode, changeSet);
        if (DEBUG) LOGGER.debug("record: depth=" + currentDepth(h));
        return true;
    }

    /** {@code sourceId} has one more edit to undo: a recorded one, or a compound that has ended. */
    protected void stepAdded(String sourceId) {
    }

    /** How many edits {@code sourceId} can undo. */
    protected int maxDepth(String sourceId) {
        return maxDepth;
    }

    @Override
    public void startCompound(String sourceId, String description) {
        Objects.requireNonNull(sourceId);
        SourceHistory h = historyFor(sourceId);
        reach.opened(sourceId);
        h.compoundOpened(1);
        h.change(() -> {
            h.activeCompounds.push(new CompoundSession(description != null ? description : "Compound"));
            return false;
        });
    }

    @Override
    public void endCompound(String sourceId) {
        Objects.requireNonNull(sourceId);
        SourceHistory h = histories.get(sourceId);
        if (h == null) return;
        h.compoundOpened(-1);
        if (h.change(() -> endInnermost(h))) stepAdded(sourceId);
    }

    /** Closes the innermost compound; whether what it held became a step. */
    private boolean endInnermost(SourceHistory h) {
        if (h.activeCompounds.isEmpty()) return false;
        CompoundSession session = h.activeCompounds.pop();
        try {
            if (session.items.isEmpty()) return false;
            return addStep(h, session.items.size() == 1 ? session.items.get(0)
                : new CompoundChangeSet(session.description, h.id, session.items));
        } finally {
            reach.closed(h.id);
        }
    }

    @Override
    public void cancelCompound(String sourceId) {
        Objects.requireNonNull(sourceId);
        SourceHistory h = histories.get(sourceId);
        if (h == null) return;
        h.compoundOpened(-1);
        h.change(() -> {
            if (!h.activeCompounds.isEmpty()) {
                h.activeCompounds.pop();
                reach.closed(sourceId);
            }
            return false;
        });
    }

    @Override
    public boolean isCompoundActive(String sourceId) {
        if (sourceId == null) return false;
        SourceHistory h = histories.get(sourceId);
        if (h == null) return false;
        return h.hasOpenCompound();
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
        move(h, () -> {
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
        });
        finish(h, done.size(), world);
        return Collections.unmodifiableList(done);
    }

    /** An undo or redo of {@code h}: {@code work} alone among the sources, with the changes made to {@code h} meanwhile put after it. */
    private void move(SourceHistory h, Runnable work) {
        int[] added = {0};
        try {
            synchronized (crossLock) {
                h.move(work, n -> added[0] = n);
            }
        } finally {
            for (int i = 0; i < added[0]; i++) stepAdded(h.id);
        }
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
        persistence.saveListsSoon(h);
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
        Map<BlockPos3i, Node> newer = leaves == null ? Collections.<BlockPos3i, Node>emptyMap() : newerByOthers(n, later, leaves);
        if (leaves == null || (newer.isEmpty() && n.beforeAt == null)) {
            n.changeSet.revert(world);
            h.lastChanged += n.changeSet.size();
            return 0;
        }
        for (Map.Entry<BlockPos3i, Node> e : newer.entrySet()) e.getValue().beforeWas(e.getKey(), beforeOf(n, leaves, e.getKey()));
        Block air = SimpleBlock.of("minecraft:air");
        int[] keptBack = {0};
        BlockEntityWriteScope.restoring(() -> {
            for (int i = leaves.size() - 1; i >= 0; i--) {
                WorldAccess there = leaves.get(i).worldOf(world);
                leaves.get(i).getBlockChangesInternal().forEach((p, ch) -> {
                    if (newer.containsKey(p)) return;
                    Block b = n.beforeAt != null ? n.beforeAt.get(p) : null;
                    if (b == null) b = ch.getBefore();
                    there.setBlock(p, b != null ? b : air);
                });
                // where it wrote the block that was there already, only an older edit undone since left something to put back
                if (n.beforeAt != null) leaves.get(i).kept().forEach((p, block) -> {
                    if (newer.containsKey(p) || !n.beforeAt.containsKey(p) || changedBy(leaves, p)) return;
                    Block b = n.beforeAt.get(p);
                    there.setBlock(p, b != null ? b : air);
                    keptBack[0]++;
                });
            }
            return null;
        });
        for (int i = leaves.size() - 1; i >= 0; i--) {
            List<ChangeSetImpl.EntityChange> ents = leaves.get(i).getEntityChangesInternal();
            for (int k = ents.size() - 1; k >= 0; k--) ents.get(k).revert(leaves.get(i).worldOf(world));
        }
        int left = 0;
        for (BlockPos3i p : newer.keySet()) if (changedBy(leaves, p)) left++;
        h.lastChanged += Math.max(0, n.changeSet.size() - left) + keptBack[0];
        return newer.size();
    }

    /** {@link #undoKeepingOthers} for a step that is checked: only on cells that still hold what it left. */
    private int undoChecked(String sourceId, Node n, List<Node> later, WorldAccess world) {
        List<ChangeSetImpl> leaves = new ArrayList<>();
        List<ChangeSet> others = new ArrayList<>();
        parts(n.changeSet, leaves, others);
        Map<BlockPos3i, Node> newer = leaves.isEmpty() ? Collections.<BlockPos3i, Node>emptyMap() : newerByOthers(n, later, leaves);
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
        List<ChangeSetImpl> leaves = histories.size() < 2 ? null : leavesOrNull(n.changeSet);   // alone: nothing of others
        int over = 0;
        if (leaves != null) {
            over = newerByOthers(n, later, leaves).size();
            foundNow(sourceId, n, leaves, world);
        }
        int again = leaves == null ? 0 : keepAgain(n, leaves, world);
        n.changeSet.apply(world);
        histories.get(sourceId).lastChanged += n.changeSet.size() + again;
        n.order = ORDER.incrementAndGet();
        return over;
    }

    /**
     * What {@code n} finds now where it is redone: others may have changed the cells since, or undone what was under
     * them, so what it recorded when it was first made may no longer be what its next undo has to put back.
     */
    private void foundNow(String sourceId, Node n, List<ChangeSetImpl> leaves, WorldAccess world) {
        int[] box = boundsOf(leaves);
        if (box == null || !reach.view(sourceId, leaves.get(0).getWorldName()).mayReach(box[0], box[1], box[2], box[3], box[4], box[5])) return;
        for (ChangeSetImpl leaf : leaves) {
            WorldAccess there = leaf.worldOf(world);
            leaf.getBlockChangesInternal().forEach((p, ch) -> {
                Block live = there.getBlock(p);
                if (!LiveBlocks.same(beforeOf(n, leaves, p), live)) n.beforeWas(p, live);
            });
        }
    }

    /** Redoes the cells {@code n} wrote with the block already there: some may hold another by now, which its undo puts back. */
    private static int keepAgain(Node n, List<ChangeSetImpl> leaves, WorldAccess world) {
        int[] written = {0};
        for (ChangeSetImpl leaf : leaves) {
            if (leaf.kept().isEmpty()) continue;
            WorldAccess there = leaf.worldOf(world);
            leaf.kept().forEach((p, block) -> {
                if (changedBy(leaves, p)) return;
                Block live = there.getBlock(p);
                if (LiveBlocks.same(block, live)) {
                    if (n.beforeAt != null && n.beforeAt.containsKey(p)) {
                        n.beforeAt.remove(p);
                        n.beforeAtChanged = true;
                    }
                    return;
                }
                n.beforeWas(p, live);
                there.setBlock(p, block);
                written[0]++;
            });
        }
        return written[0];
    }

    private static boolean changedBy(List<ChangeSetImpl> leaves, BlockPos3i p) {
        for (ChangeSetImpl leaf : leaves) if (leaf.getBlockChangesInternal().containsKey(p)) return true;
        return false;
    }

    /**
     * How many cells the source's last undo left because another source changed them later, or its last redo wrote
     * over because another source changed them since.
     */
    public int lastAcrossOthers(String sourceId) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return 0;
        return h.read(() -> h.lastAcrossOthers, was -> was.acrossOthers);
    }

    /** How many cells the source's last undo or redo left because they changed since a step from before the restart. */
    public int lastChangedSince(String sourceId) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return 0;
        return h.read(() -> h.lastChangedSince, was -> was.changedSince);
    }

    /** How many cells the source's last undo or redo changed; an entity counts as one. */
    public int lastChanged(String sourceId) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return 0;
        return h.read(() -> h.lastChanged, was -> was.changed);
    }

    /** The edits the source's last undo or redo went past because their files are broken: what each was, and its file. */
    public List<String> lastSkipped(String sourceId) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return Collections.emptyList();
        return h.read(() -> new ArrayList<>(h.lastSkipped), was -> was.skipped);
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
                    // written with the block already there: its own like the others, but alone nothing to take back,
                    // unless an older edit was undone under it
                    leaf.kept().forEach((p, block) -> {
                        long[] sp = span.get(p);
                        if (sp != null) sp[1] = n.order;
                        else if (n.beforeAt != null && n.beforeAt.containsKey(p) && where.test(p)) {
                            touched[0] = true;
                            span.put(p, new long[]{n.order, n.order});
                            firstBefore.put(p, n.beforeAt.get(p));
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
                    java.util.function.BiConsumer<BlockPos3i, Block> theirs = (p, block) -> {
                        long[] sp = span.get(p);
                        if (sp == null || x.order < sp[0]) return;
                        if (x.order > sp[1]) keep.add(p);
                        else between.put(p, block);
                    };
                    leaf.kept().forEach(theirs);
                    leaf.getBlockChangesInternal().forEach((p, ch) -> theirs.accept(p, ch.getAfter()));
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
            Block kept = leaf.kept().at(p);
            if (kept != null) return kept;
        }
        return null;
    }

    /**
     * The cells {@code n}'s undo would change that another source's edit, still in the world and newer than {@code n},
     * also wrote (the same block too), each with the oldest such edit. Usually none: nobody else edited there since.
     */
    private Map<BlockPos3i, Node> newerByOthers(Node n, List<Node> later, List<ChangeSetImpl> leaves) {
        if (later.isEmpty()) return Collections.emptyMap();
        int[] box = boundsOf(leaves);
        Map<BlockPos3i, Node> found = new HashMap<>();
        for (Node x : later) {
            List<ChangeSetImpl> xs = leavesOrNull(x.changeSet);
            if (xs == null) continue;
            for (ChangeSetImpl leaf : xs) {
                if (!overlaps(box, leaf) || !leaf.isIn(leaves.get(0).getWorldName())) continue;
                java.util.function.Consumer<BlockPos3i> theirs = p -> {
                    if (found.containsKey(p)) return;
                    if (changedBy(leaves, p) || n.beforeAt != null && n.beforeAt.containsKey(p)) found.put(p, x);
                };
                leaf.getBlockChangesInternal().forEach((p, ch) -> theirs.accept(p));
                leaf.kept().forEach((p, block) -> theirs.accept(p));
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
            int[] its = leaf.computeBoundsOrNull();
            if (box == null) box = its;
            else if (its != null) {
                for (int i = 0; i < 3; i++) {
                    box[i] = Math.min(box[i], its[i]);
                    box[i + 3] = Math.max(box[i + 3], its[i + 3]);
                }
            }
        }
        return box;
    }

    private static boolean overlaps(int[] box, ChangeSetImpl leaf) {
        int[] its = box == null ? null : leaf.computeBoundsOrNull();
        return its != null && its[0] <= box[3] && its[3] >= box[0] && its[1] <= box[4] && its[4] >= box[1]
            && its[2] <= box[5] && its[5] >= box[2];
    }

    @Override
    public int redo(String sourceId, int times, WorldAccess world) {
        Objects.requireNonNull(sourceId);
        Objects.requireNonNull(world);
        SourceHistory h = histories.get(sourceId);
        if (h == null) return 0;
        int[] done = {0};
        move(h, () -> {
            startCounting(h);
            for (int i = 0; i < times; i++) {
                Node next = pickRedoChild(h);
                if (next == null) break;
                try {
                    h.lastAcrossOthers += redoAsNewest(sourceId, next, world);
                    done[0]++;
                } catch (DiskBackedChangeSet.Unreadable broken) {
                    skip(h, next, broken);
                } catch (InputException refused) {
                    if (done[0] == 0 && h.lastSkipped.isEmpty()) throw refused;
                    break;
                }
                h.cursor = next;
                h.redoBranchIndex = -1;
            }
        });
        finish(h, done[0], world);
        return done[0];
    }

    @Override
    public void clearHistory(String sourceId) {
        SourceHistory removed = histories.remove(sourceId);
        if (removed == null) return;
        synchronized (removed.lock) {
            HistoryPersistence.deleteSubtreeFiles(removed.root);
        }
        persistence.forgetSource(sourceId);
        reach.forget(sourceId);
    }

    @Override
    public List<ChangeSet> undoList(String sourceId, int max) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return Collections.emptyList();
        return h.read(() -> undoSteps(h, max), was -> first(was.undo, max));
    }

    private static List<ChangeSet> first(List<ChangeSet> steps, int max) {
        return new ArrayList<>(steps.subList(0, Math.max(0, Math.min(max, steps.size()))));
    }

    private static List<ChangeSet> undoSteps(SourceHistory h, int max) {
        List<ChangeSet> out = new ArrayList<>();
        for (Node n = h.cursor; n != null && n != h.root && n.changeSet != null && out.size() < max; n = n.parent) {
            out.add(n.changeSet);
        }
        return out;
    }

    @Override
    public Set<String> sources() {
        return new HashSet<>(histories.keySet());
    }

    @Override
    public List<ChangeSet> redoList(String sourceId, int max) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return Collections.emptyList();
        return h.read(() -> redoSteps(h, max), was -> first(was.redo, max));
    }

    private static List<ChangeSet> redoSteps(SourceHistory h, int max) {
        List<ChangeSet> out = new ArrayList<>();
        Node next = pickRedoChild(h);
        while (next != null && next.changeSet != null && out.size() < max) {
            out.add(next.changeSet);
            // past the first step redo follows the newest branch
            next = next.children.isEmpty() ? null : next.children.get(next.children.size() - 1);
        }
        return out;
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
        return h.read(() -> h.cursor.children.size(), was -> was.branches.size());
    }

    @Override
    public List<BranchInfo> getBranches(String sourceId) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return Collections.emptyList();
        return h.read(() -> branches(h), was -> new ArrayList<>(was.branches));
    }

    private static List<BranchInfo> branches(SourceHistory h) {
        List<BranchInfo> result = new ArrayList<>();
        List<Node> children = h.cursor.children;
        // List in reverse order (most recent first = index 0)
        for (int i = children.size() - 1; i >= 0; i--) {
            Node child = children.get(i);
            result.add(new BranchInfo(children.size() - 1 - i, child.subtreeSize(), summarize(child)));
        }
        return result;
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

    @Override
    public boolean dropUnchanged(String sourceId, WorldAccess world) {
        SourceHistory h = histories.get(sourceId);
        if (h == null) return false;
        Node newest;
        ChangeSet changes;
        synchronized (h.lock) {
            newest = h.cursor;
            changes = newest.changeSet;
        }
        if (changes == null || !changedNothing(changes, world)) return false;
        synchronized (h.lock) {
            if (h.cursor != newest || !newest.children.isEmpty()) return false;
            h.cursor = newest.parent;
            h.cursor.children.remove(newest);
            h.redoBranchIndex = -1;
            HistoryPersistence.deleteFile(newest);
        }
        persistence.saveListsSoon(h);
        return true;
    }

    /** Whether every cell of {@code cs} holds the block it had, data included; entities and biomes count as a change. */
    private static boolean changedNothing(ChangeSet cs, WorldAccess world) {
        List<ChangeSetImpl> leaves = leavesOrNull(cs);
        if (leaves == null) return false;
        for (ChangeSetImpl leaf : leaves) {
            // a cell it wrote with the block already there is its own now: forgotten, another player's undo would take it
            if (!leaf.getEntityChangesInternal().isEmpty() || !leaf.kept().isEmpty()) return false;
            for (Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange> c : leaf.getBlockChangesInternal().entrySet()) {
                if (!BlockChangeTable.sameBlock(c.getValue().getBefore(), world.getBlock(c.getKey()))) return false;
            }
        }
        return true;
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

    /** Forgets the oldest edits past {@link #maxDepth(String)}, one at a time. */
    private void pruneOldBranches(SourceHistory h) {
        for (int over = currentDepth(h) - maxDepth(h.id); over > 0; over--) HistoryPersistence.forgetOldest(h);
    }

    static long estimateChangeSetBytes(ChangeSet cs) {
        return HistoryPersistence.estimateChangeSetBytes(cs);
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
