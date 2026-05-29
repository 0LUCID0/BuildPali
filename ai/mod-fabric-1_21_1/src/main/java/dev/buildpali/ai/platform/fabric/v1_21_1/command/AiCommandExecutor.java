package dev.buildpali.ai.platform.fabric.v1_21_1.command;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tracks the execution completion of AI commands.
 * Allows waiting for a command to complete before executing the next one.
 */
public class AiCommandExecutor {
    private static final Logger LOG = LoggerFactory.getLogger(AiCommandExecutor.class);

    private volatile boolean isExecuting = false;
    private volatile boolean isCompleted = false;
    private volatile Exception lastError = null;
    private final long timeoutMs;

    public AiCommandExecutor(long timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    /**
     * Mark the command as started
     */
    public void markStarted() {
        this.isExecuting = true;
        this.isCompleted = false;
        this.lastError = null;
        LOG.debug("Command execution started");
    }

    /**
     * Mark the command as completed successfully
     */
    public void markCompleted() {
        this.isExecuting = false;
        this.isCompleted = true;
        this.lastError = null;
        LOG.debug("Command execution completed");
    }

    /**
     * Mark the command as failed
     */
    public void markFailed(Exception error) {
        this.isExecuting = false;
        this.isCompleted = false;
        this.lastError = error;
        LOG.warn("Command execution failed: {}", error.getMessage());
    }

    /**
     * Wait for the command to complete or timeout
     * @return true if command completed, false if timeout
     */
    public boolean waitForCompletion() {
        long startTime = System.currentTimeMillis();
        while (System.currentTimeMillis() - startTime < timeoutMs) {
            if (isCompleted) {
                LOG.debug("Command completed within timeout");
                return true;
            }
            if (lastError != null) {
                LOG.warn("Command failed: {}", lastError.getMessage());
                return false;
            }
            try {
                Thread.sleep(100); // Check every 100ms
            } catch (InterruptedException ignored) {}
        }
        LOG.warn("Command completion timeout ({}ms)", timeoutMs);
        return false;
    }

    /**
     * Check if command is currently executing
     */
    public boolean isExecuting() {
        return isExecuting;
    }

    /**
     * Check if command has completed
     */
    public boolean isCompleted() {
        return isCompleted;
    }

    /**
     * Get the last error, if any
     */
    public Exception getLastError() {
        return lastError;
    }

    /**
     * Reset the executor for reuse
     */
    public void reset() {
        this.isExecuting = false;
        this.isCompleted = false;
        this.lastError = null;
    }
}
