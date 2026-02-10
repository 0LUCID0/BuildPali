package dev.buildpali.ai.platform.fabric.v1_21_1.command;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Tracks the execution completion of AI commands.
 * Allows waiting for a command to complete before executing the next one.
 */
public class AiCommandExecutor {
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
        System.out.println("[AI] Command execution started");
    }

    /**
     * Mark the command as completed successfully
     */
    public void markCompleted() {
        this.isExecuting = false;
        this.isCompleted = true;
        this.lastError = null;
        System.out.println("[AI] Command execution completed");
    }

    /**
     * Mark the command as failed
     */
    public void markFailed(Exception error) {
        this.isExecuting = false;
        this.isCompleted = false;
        this.lastError = error;
        System.out.println("[AI] Command execution failed: " + error.getMessage());
    }

    /**
     * Wait for the command to complete or timeout
     * @return true if command completed, false if timeout
     */
    public boolean waitForCompletion() {
        long startTime = System.currentTimeMillis();
        while (System.currentTimeMillis() - startTime < timeoutMs) {
            if (isCompleted) {
                System.out.println("[AI] Command completed within timeout");
                return true;
            }
            if (lastError != null) {
                System.out.println("[AI] Command failed: " + lastError.getMessage());
                return false;
            }
            try {
                Thread.sleep(100); // Check every 100ms
            } catch (InterruptedException ignored) {}
        }
        System.out.println("[AI] Command completion timeout (" + timeoutMs + "ms)");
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
