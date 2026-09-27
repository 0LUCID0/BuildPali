package dev.buildpali.core.logic.clipboard;

import dev.buildpali.core.logic.clipboard.BlockStateRegistry.BlockState;

import java.util.*;
import java.util.function.Consumer;

/**
 * Groups block states by block type to ensure sequential ID assignment for optimal palette compression.
 */
public final class BlockStateGroupingStrategy {

    private BlockStateGroupingStrategy() {}

    /**
     * Groups states by block type and passes each non-air state sequentially to registrar.
     *
     * @param states the collection of states
     * @param registrar consumer receiving each state
     * @return count of distinct block types processed
     */
    public static int registerGroupedStates(Collection<BlockState> states, Consumer<BlockState> registrar) {
        if (states == null || states.isEmpty()) {
            return 0;
        }

        Map<String, List<BlockState>> grouped = new LinkedHashMap<>();

        for (BlockState state : states) {
            if (state.isAir()) continue;
            String blockType = state.getBlockType();
            grouped.computeIfAbsent(blockType, k -> new ArrayList<>()).add(state);
        }

        int blockTypeCount = 0;
        for (Map.Entry<String, List<BlockState>> entry : grouped.entrySet()) {
            for (BlockState state : entry.getValue()) {
                registrar.accept(state);
            }
            blockTypeCount++;
        }

        return blockTypeCount;
    }
}
