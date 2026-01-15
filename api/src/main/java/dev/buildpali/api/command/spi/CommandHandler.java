package dev.buildpali.api.command.spi;

import dev.buildpali.api.command.model.CommandContext;

import java.util.concurrent.CompletableFuture;

/**
 * Handler for executing commands.
 */
@FunctionalInterface
public interface CommandHandler {
    /**
     * Enum representing workload hints for command execution.
     */
    enum WorkloadHint {
        /** Command is lightweight and can run on any thread */
        LIGHT,
        /** Command is CPU-intensive and should run on worker threads */
        CPU_INTENSIVE,
        /** Command must run on the main/server thread */
        MAIN_THREAD_ONLY
    }

    /**
     * Execute the command with the given context.
     * @return 0 for failure, 1 for success
     */
    int execute(CommandContext context) throws Exception;

    /**
     * Execute the command asynchronously.
     * Default implementation calls execute() in a CompletableFuture.
     */
    default CompletableFuture<Integer> executeAsync(CommandContext context) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return execute(context);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    /**
     * Get the workload hint for this command.
     * Default is LIGHT.
     */
    default WorkloadHint getWorkloadHint() {
        return WorkloadHint.LIGHT;
    }
}

