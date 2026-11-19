package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Map;

/**
 * Internal pending change representations for AsyncEditSession.
 */
class EditSessionPendingChanges {

    static class PendingChange implements BatchOperation.BlockChange {
        private final BlockPos3i position;
        private final Block block;

        PendingChange(BlockPos3i position, Block block) {
            this.position = position;
            this.block = block;
        }

        @Override
        public BlockPos3i getPosition() {
            return position;
        }

        @Override
        public Block getBlock() {
            return block;
        }
    }

}
