package dev.buildpali.ai.platform.fabric.v1_21_1.command;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Tracks the execution completion of AI commands.
 * Allows waiting for a command to complete before executing the next one.
 */
public class AiCommandExecutor {
    private static final Logger LOG = LoggerFactory.getLogger(AiCommandExecutor.class);

    private final long timeoutMs;
    private final CountDownLatch latch = new CountDownLatch(1);
    private volatile boolean started = false;
    private volatile boolean failed = false;
    private volatile Exception lastError = null;
    private volatile List<String> editIds = Collections.emptyList();
    private volatile int changedBlocks;
    private volatile Long seed;

    public AiCommandExecutor(long timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    /**
     * Mark the command as started
     */
    public void markStarted() {
        this.started = true;
        LOG.debug("Command execution started");
    }

    /**
     * Mark the command as completed successfully
     */
    public void markCompleted() {
        markCompleted(Collections.emptyList(), 0, null);
    }

    /**
     * Mark the command as completed, naming the edits it made and how many blocks they changed
     */
    public void markCompleted(List<String> editIds, int changedBlocks, Long seed) {
        if (latch.getCount() == 0) return;
        this.editIds = editIds;
        this.changedBlocks = changedBlocks;
        this.seed = seed;   // already terminal (e.g. failed): keep the first outcome, don't clear an error
        this.failed = false;
        this.lastError = null;
        latch.countDown();
        LOG.debug("Command execution completed");
    }

    /**
     * Mark the command as failed
     */
    public void markFailed(Exception error) {
        this.failed = true;
        this.lastError = error;
        latch.countDown();
        LOG.warn("Command execution failed", error);
    }

    /**
     * Wait for the command to complete or timeout
     * @return true if command completed, false if timeout
     */
    public boolean waitForCompletion() {
        try {
            if (!latch.await(timeoutMs, TimeUnit.MILLISECONDS)) {
                LOG.warn("Command completion timeout ({}ms)", timeoutMs);
                return false;
            }
            return !failed;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /**
     * Check if command is currently executing
     */
    public boolean isExecuting() {
        return started && latch.getCount() > 0;
    }

    /**
     * Check if command has completed
     */
    public boolean isCompleted() {
        return latch.getCount() == 0 && !failed;
    }

    /**
     * Get the last error, if any
     */
    public Exception getLastError() {
        return lastError;
    }

    /** The IDs of the edits the command made (empty when it changed nothing or failed). */
    public List<String> getEditIds() {
        return editIds;
    }

    /** Blocks the command's edits changed. */
    public int getChangedBlocks() {
        return changedBlocks;
    }

    /** The seed the command's random patterns used ({@code seed=} repeats it), or null if it used none. */
    public Long getSeed() {
        return seed;
    }
}
