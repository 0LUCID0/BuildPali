package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.msg.InputException;

/** Refuses an edit that writes more cells than its player's group may change at once; nothing of it was written. */
public final class BlockLimitException extends InputException {

    public BlockLimitException(int max) {
        super("msg.limit.blocks_over",
            "One edit may change at most " + max + " blocks in your group (maxBlocksPerEdit): this one is bigger, nothing was changed",
            "max", max);
    }
}
