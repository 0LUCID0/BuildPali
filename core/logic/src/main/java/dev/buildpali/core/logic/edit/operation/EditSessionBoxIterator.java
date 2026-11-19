package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Handles coordinate iteration across a 3D bounding box, as well as bulk
 * block swaps and remaps for AsyncEditSession.
 */
class EditSessionBoxIterator {

    private EditSessionBoxIterator() {}

    /**
     * Iterates all positions in the bounding box between pos1 and pos2.
     *
     * @param pos1 first bounding coordinate
     * @param pos2 second bounding coordinate
     * @param buffer change buffer
     * @param bufferSize maximum buffer capacity before flushing
     * @param flushInternalAction action to flush buffer when capacity reached
     * @param action coordinate consumer
     */
    static void iterateBox(BlockPos3i pos1, BlockPos3i pos2,
                           List<EditSessionPendingChanges.PendingChange> buffer,
                           int bufferSize,
                           Runnable flushInternalAction,
                           Consumer<BlockPos3i> action) {
        int minX = Math.min(pos1.getX(), pos2.getX());
        int minY = Math.min(pos1.getY(), pos2.getY());
        int minZ = Math.min(pos1.getZ(), pos2.getZ());
        int maxX = Math.max(pos1.getX(), pos2.getX());
        int maxY = Math.max(pos1.getY(), pos2.getY());
        int maxZ = Math.max(pos1.getZ(), pos2.getZ());

        synchronized (buffer) {
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        action.accept(BlockPos3i.of(x, y, z));
                    }
                }
            }
            if (buffer.size() >= bufferSize) {
                flushInternalAction.run();
            }
        }
    }

}
