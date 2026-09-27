package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles section boundary calculation and splitting for AsyncEditSession.
 * An edit that goes a section at a time hands each section over whole,
 * and a whole section is written in one go.
 */
class EditSessionSectionFlusher {

    private EditSessionSectionFlusher() {}

    /**
     * Splits trailing changes belonging to the same section before flushing.
     *
     * @param buffer the pending change buffer
     * @param flushInternalAction the flush routine to execute
     */
    static void flushFull(List<EditSessionPendingChanges.PendingChange> buffer, Runnable flushInternalAction) {
        int n = buffer.size();
        if (n == 0) {
            return;
        }
        BlockPos3i last = buffer.get(n - 1).getPosition();
        int sx = last.getX() >> 4, sy = last.getY() >> 4, sz = last.getZ() >> 4;
        int from = n - 1;
        while (from > 0) {
            BlockPos3i p = buffer.get(from - 1).getPosition();
            if (p.getX() >> 4 != sx || p.getY() >> 4 != sy || p.getZ() >> 4 != sz) {
                break;
            }
            from--;
        }
        if (from == 0) {   // one section, all of it: nothing to wait for
            flushInternalAction.run();
            return;
        }
        List<EditSessionPendingChanges.PendingChange> rest = new ArrayList<>(buffer.subList(from, n));
        buffer.subList(from, n).clear();
        flushInternalAction.run();
        buffer.addAll(rest);
    }
}
