package dev.buildpali.api.history;

import dev.buildpali.api.io.WorldAccess;

import java.util.List;

/**
 * Extension of HistoryService with branching undo-tree support.
 *
 * <p>When a new action is recorded after an undo, instead of discarding
 * the redo chain (linear behaviour), a new <em>branch</em> is created
 * alongside the existing redo chain.  The user can then switch between
 * branches to re-explore any past state.</p>
 *
 * <h2>Tree structure</h2>
 * <pre>
 *  root ← op1 ← op2 ← op3     (branch 0, original)
 *               ↖ op4 ← op5   (branch 1, created after undo-to-op2 then new op)
 * </pre>
 *
 * <p>The {@code record / undo / redo} methods from {@link HistoryService}
 * continue to work exactly as before; the new methods here expose the
 * branch dimension.</p>
 */
public interface BranchHistoryService extends HistoryService {

    /**
     * Returns how many branches exist at the current node's parent
     * (i.e. how many alternative futures are available from here).
     *
     * @param sourceId owner of the history
     * @return number of sibling branches (1 = no branching, we are on the only path)
     */
    int branchCount(String sourceId);

    /**
     * Returns short labels for each branch: index, size, and first-commit summary.
     *
     * @param sourceId owner of the history
     * @return immutable list of branch descriptors
     */
    List<BranchInfo> getBranches(String sourceId);

    /**
     * Switch the redo cursor to a different child branch (0-indexed).
     * After this call, {@code redo()} will follow that branch.
     *
     * @param sourceId   owner of the history
     * @param branchIndex 0 = most recent branch, 1 = next older, etc.
     * @return true if the switch succeeded
     */
    boolean switchBranch(String sourceId, int branchIndex);

    /**
     * Forgets the newest edit when every cell it recorded holds the block it had before, so that a redo does not find it
     * in place of the edit undone before it. What was recorded may be read from disk: not for the server thread.
     *
     * @param sourceId owner of the history
     * @param world    the world as the edit left it: what an edit places may be recorded without the states it did not name
     * @return true when it changed nothing and is gone; false when it changed something, and stays
     */
    boolean dropUnchanged(String sourceId, WorldAccess world);

    /**
     * Lightweight descriptor of a single branch visible from the current node.
     */
    final class BranchInfo {
        public final int index;
        public final int size;          // total nodes in that subtree
        public final String summary;    // first-commit description

        public BranchInfo(int index, int size, String summary) {
            this.index   = index;
            this.size    = size;
            this.summary = summary;
        }

        @Override
        public String toString() {
            return String.format("[%d] %d op(s) — %s", index, size, summary);
        }
    }
}

