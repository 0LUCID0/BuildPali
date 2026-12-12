package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.msg.InputException;

/**
 * Refuses an edit whose mask or pattern reads neighbouring cells when it would hold more changes than the cap:
 * such an edit writes nothing until its whole area is decided, so its size is bounded by memory, not by time.
 */
public final class HeldWritesLimitException extends InputException {

    public HeldWritesLimitException(int limit) {
        super("msg.engine.neighbour_reads_too_large",
            "This edit reads neighbouring blocks, so its changes wait until the whole area is decided; "
                + "it changes more than " + limit + " blocks. Edit a smaller area.",
            "limit", limit);
    }
}
