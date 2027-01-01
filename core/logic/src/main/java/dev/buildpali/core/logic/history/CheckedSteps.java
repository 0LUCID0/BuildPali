package dev.buildpali.core.logic.history;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.blockentity.BlockEntityWriteScope;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Undoes or redoes a step kept from before a restart, cell by cell and only where the world still holds what the step
 * left there: the world may be older than the step (a stop before it was saved), newer, or partly either.
 */
final class CheckedSteps {

    /** Cells read before they are written, so that reading rarely waits for the writes. */
    private static final int BATCH = 65_536;

    private final WorldAccess world;
    private final boolean back;
    private final Map<BlockPos3i, Block> beforeAt;
    private final Set<BlockPos3i> theirs;
    private ChangeSetImpl batch;
    private int changed, left;

    private CheckedSteps(WorldAccess world, boolean back, Map<BlockPos3i, Block> beforeAt, Set<BlockPos3i> theirs) {
        this.world = world;
        this.back = back;
        this.beforeAt = beforeAt;
        this.theirs = theirs;
        this.batch = new ChangeSetImpl("", "").madeIn(world.getWorldName());
    }

    /**
     * Puts the cells of {@code leaves} back ({@code back}) or on again; {@code beforeAt} (null: none) overrides what
     * they held before, the cells in {@code theirs} are not looked at.
     *
     * @return how many cells were changed, and how many left as they are because they hold neither what the step left
     *     nor what it is to put there
     */
    static int[] write(List<ChangeSetImpl> leaves, WorldAccess world, boolean back,
                     Map<BlockPos3i, Block> beforeAt, Set<BlockPos3i> theirs) {
        int[] cells = new int[2];
        for (ChangeSetImpl whole : perWorld(leaves)) {
            CheckedSteps step = new CheckedSteps(whole.worldOf(world), back, beforeAt, theirs);
            step.cells(whole.tableInternal());
            step.kept(whole);
            step.put();
            cells[0] += step.changed;
            cells[1] += step.left;
        }
        return cells;
    }

    /** A cell several parts of a step changed is looked at once: from before the first of them to after the last. */
    private static Collection<ChangeSetImpl> perWorld(List<ChangeSetImpl> leaves) {
        if (leaves.size() < 2) return leaves;
        Map<String, ChangeSetImpl> whole = new LinkedHashMap<>();
        for (ChangeSetImpl leaf : leaves) {
            ChangeSetImpl to = whole.computeIfAbsent(String.valueOf(leaf.getWorldName()),
                k -> new ChangeSetImpl("", "").madeIn(leaf.getWorldName()));
            leaf.getBlockChangesInternal().forEach((p, ch) -> to.recordBlockChange(p, ch.getBefore(), ch.getAfter()));
            leaf.kept().forEach((p, b) -> to.recordKept(PackedPos.pack(p.getX(), p.getY(), p.getZ()), b));
        }
        return whole.values();
    }

    /** In the order ChangeSetImpl writes: an undo newest first, so that a column comes down from its top. */
    private void cells(BlockChangeTable table) {
        BlockChangeTable.Snapshot s = table.snapshot();
        List<BlockChangeTable.SectionEntry> sections = table.sectionSnapshots();
        for (int i = 0; i < s.size; i++) {
            int e = back ? s.size - 1 - i : i;
            cell(s.pos(e), s.palette[s.beforeAt(e)], s.palette[s.afterAt(e)]);
        }
        for (int i = 0; i < sections.size(); i++) section(sections.get(back ? sections.size() - 1 - i : i));
    }

    private void section(BlockChangeTable.SectionEntry sec) {
        Block[] bPal = sec.before.palette(), aPal = sec.after.palette();
        short[] bIdx = sec.before.unpackIndicesOrNull(), aIdx = sec.after.unpackIndicesOrNull();
        for (int i = 0; i < 4096; i++) {
            int at = back ? 4095 - i : i;
            Block before = bIdx == null ? bPal[0] : bPal[bIdx[at] & 0xFFFF];
            Block after = aIdx == null ? aPal[0] : aPal[aIdx[at] & 0xFFFF];
            if (BlockChangeTable.sameBlock(before, after)) continue;
            cell(new BlockPos3i((sec.sectionX << 4) + (at & 15), (sec.sectionY << 4) + (at >> 8),
                (sec.sectionZ << 4) + ((at >> 4) & 15)), before, after);
        }
    }

    /** The cells it wrote with the block there already: something to do only where what was there before is another now. */
    private void kept(ChangeSetImpl whole) {
        if (beforeAt == null || whole.kept().isEmpty()) return;
        Map<BlockPos3i, ChangeSetImpl.BlockChange> changes = whole.getBlockChangesInternal();
        whole.kept().forEach((p, b) -> {
            if (beforeAt.containsKey(p) && !changes.containsKey(p)) cell(p, b, b);
        });
    }

    private void cell(BlockPos3i p, Block recordedBefore, Block after) {
        if (theirs.contains(p)) return;
        Block before = beforeAt != null && beforeAt.containsKey(p) ? beforeAt.get(p) : recordedBefore;
        Block expected = back ? after : before, target = back ? before : after;
        Block live = world.getBlock(p);
        if (LiveBlocks.same(expected, live)) {
            batch.recordBlockChange(p, live, target != null ? target : dev.buildpali.api.world.impl.SimpleBlock.of("minecraft:air"));
            changed++;
            if (batch.size() >= BATCH) put();
        } else if (!LiveBlocks.same(target, live)) {
            left++;
        }
    }

    private void put() {
        if (batch.isEmpty()) return;
        ChangeSetImpl now = batch;
        batch = new ChangeSetImpl("", "").madeIn(world.getWorldName());
        if (!back) {
            now.apply(world);
            return;
        }
        // an undo puts back what the world held: its block-entity data passes the policy as it was
        BlockEntityWriteScope.restoring(() -> {
            now.apply(world);
            return null;
        });
    }
}
