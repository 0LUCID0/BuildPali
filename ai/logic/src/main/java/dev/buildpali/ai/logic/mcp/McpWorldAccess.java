package dev.buildpali.ai.logic.mcp;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.List;
import java.util.function.Supplier;

/**
 * The world as the MCP tools read and change it. A platform overrides the caller methods so that a program's edits go
 * through the same path, checks and undo as a player's; the defaults serve worlds without a game.
 */
public interface McpWorldAccess extends WorldAccess {

    String DEFAULT_AIR_BLOCK = "minecraft:air";

    default String getBlockId(BlockPos3i pos) {
        Block b = getBlock(pos);
        return b != null ? b.getId() : DEFAULT_AIR_BLOCK;
    }

    void setBlockId(BlockPos3i pos, String blockId);

    default int getMinY() {
        return -64;
    }

    default int getMaxY() {
        return 319;
    }

    /** The world the caller's owner is in. */
    default McpWorldAccess of(McpCallerContext caller) {
        return this;
    }

    /** Runs {@code work}, which reads the world many times, where the world is read. */
    default <T> T onWorldThread(Supplier<T> work) {
        return work.get();
    }

    /** Whether the caller may write at {@code pos} without asking, at its level. */
    default boolean reaches(McpCallerContext caller, BlockPos3i pos) {
        return true;
    }

    /**
     * Writes a proposal's blocks as the caller's own edit and records it; {@code approved}: its owner said yes to it.
     * Returns the edit's id, or null when it is still being written.
     */
    default String write(McpCallerContext caller, EditProposal proposal, boolean approved, HistoryService history) {
        ChangeSet change = proposal.toChangeSet();
        change.apply(this);
        if (history != null) history.record(caller.getId(), change);
        return change.getId();
    }

    /** Takes back the caller's last {@code times} edits. */
    default List<ChangeSet> undo(McpCallerContext caller, int times, HistoryService history) {
        return history.undoChangeSets(caller.getId(), times, this);
    }
}
