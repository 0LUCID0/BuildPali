package dev.buildpali.core.logic.history;

import dev.buildpali.api.annotations.SPI;
import dev.buildpali.api.history.BranchHistoryService;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditEvents;
import dev.buildpali.api.io.WorldAccess;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.HashSet;
import java.util.Set;

/**
 * Tree-based undo/redo history that supports branching.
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
        final ChangeSet changeSet;  // null only for the virtual root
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

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-history");
    private static final boolean DEBUG =
            Boolean.parseBoolean(System.getProperty("buildpali.history.debug", "false"));

    public HistoryServiceImpl(int maxHistorySize) {
        if (maxHistorySize < 1) throw new IllegalArgumentException("maxHistorySize must be >= 1");
        this.maxDepth = maxHistorySize;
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
                Node newNode = new Node(toCommit, h.cursor);
                h.cursor.children.add(newNode);
                h.cursor = newNode;
                h.redoBranchIndex = -1;
                pruneOldBranches(h);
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
        histories.remove(sourceId);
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
                h.root.children.remove(0);
            } else {
                break;
            }
        }
    }

    /** One-line summary of a node for branch listing. */
    private static String summarize(Node n) {
        if (n == null || n.changeSet == null) return "(empty)";
        String desc = n.changeSet.toString();
        if (desc != null && desc.length() > 40) desc = desc.substring(0, 40) + "…";
        return desc != null ? desc : "(change)";
    }
}
