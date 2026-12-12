package dev.buildpali.ai.logic.execution;

import dev.buildpali.api.history.EditEvents;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Watches one source's edits while a command runs, so the caller knows by edit ID when they are done and how they ended.
 *
 * <p>Open it before dispatching the command and close it after. Edits that started while it was open are pending
 * until they finish; recorded ones give the result's edit IDs and changed-block count, and a reverted one (a cancelled
 * job) makes the command a failure.
 */
public final class EditWatch implements EditEvents.Listener, AutoCloseable {

    private final String sourceId;
    private final Set<String> pending = new LinkedHashSet<>();
    private final List<String> recorded = new ArrayList<>();
    private int changed;
    private boolean reverted;
    private Long seed;
    private String refusal;

    private EditWatch(String sourceId) {
        this.sourceId = sourceId;
    }

    /** Starts watching {@code sourceId}'s edits. */
    public static EditWatch open(String sourceId) {
        EditWatch watch = new EditWatch(sourceId);
        EditEvents.addListener(watch);
        return watch;
    }

    @Override
    public synchronized void started(String source, String editId) {
        if (sourceId.equals(source)) {
            pending.add(editId);
        }
    }

    @Override
    public synchronized void finished(String source, String editId, EditEvents.Status status, int count) {
        if (!sourceId.equals(source)) {
            return;
        }
        pending.remove(editId);
        if (status == EditEvents.Status.RECORDED) {
            recorded.add(editId);
            changed += count;
        } else if (status == EditEvents.Status.REVERTED) {
            reverted = true;
        }
    }

    @Override
    public synchronized void seeded(String source, long value) {
        if (sourceId.equals(source)) {
            seed = value;
        }
    }

    @Override
    public synchronized void refused(String source, String message) {
        if (sourceId.equals(source) && refusal == null) {
            refusal = message == null || message.isEmpty() ? "the command was refused" : message;
        }
    }

    /** Why the command was refused inside its job, or null if it was not (the first reason when several came). */
    public synchronized String refusal() {
        return refusal;
    }

    /** The seed the command's random patterns used, or null if it ran none (the last one when several were set). */
    public synchronized Long seed() {
        return seed;
    }

    /** True while an edit that started during the watch has not finished. */
    public synchronized boolean hasPending() {
        return !pending.isEmpty();
    }

    /** The IDs of the edits that reached history, in the order they finished. */
    public synchronized List<String> editIds() {
        return Collections.unmodifiableList(new ArrayList<>(recorded));
    }

    /** Blocks changed by the recorded edits. */
    public synchronized int changedBlocks() {
        return changed;
    }

    /** True if an edit was cancelled and rolled back. */
    public synchronized boolean wasReverted() {
        return reverted;
    }

    @Override
    public void close() {
        EditEvents.removeListener(this);
    }
}
