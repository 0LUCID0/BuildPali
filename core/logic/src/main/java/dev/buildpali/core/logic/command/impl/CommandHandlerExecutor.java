package dev.buildpali.core.logic.command.impl;

import dev.buildpali.api.command.model.CommandContext;
import dev.buildpali.api.command.spi.CommandHandler;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Executes CommandHandlers with optional async support.
 */
public class CommandHandlerExecutor {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-command");

    private final CommandRegistryImpl registry;
    private final Executor asyncExecutor;

    public CommandHandlerExecutor(CommandRegistryImpl registry, Executor asyncExecutor) {
        this.registry = Objects.requireNonNull(registry, "registry cannot be null");
        this.asyncExecutor = Objects.requireNonNull(asyncExecutor, "asyncExecutor cannot be null");
    }

    /**
     * Execute a command synchronously.
     */
    public void executeSynchronous(String commandName, CommandContext context) {
        CommandHandler handler = requireHandler(commandName);
        executeHandler(handler, commandName, context);
    }

    /**
     * Execute a command asynchronously based on its workload hint.
     */
    public CompletableFuture<Void> executeAsynchronous(String commandName, CommandContext context) {
        CommandHandler handler = registry.getHandler(commandName);
        if (handler == null) {
            return failedFuture(new IllegalArgumentException("No handler registered for command: " + commandName));
        }

        if (handler.getWorkloadHint() == CommandHandler.WorkloadHint.MAIN_THREAD_ONLY) {
            return executeMainThread(handler, commandName, context);
        }

        return CompletableFuture.runAsync(() -> executeHandler(handler, commandName, context), asyncExecutor)
            .exceptionally(ex -> {
                logAsyncFailure(commandName, ex);
                return null;
            });
    }

    private CommandHandler requireHandler(String commandName) {
        CommandHandler handler = registry.getHandler(commandName);
        if (handler == null) {
            throw new IllegalArgumentException("No handler registered for command: " + commandName);
        }
        return handler;
    }

    private void executeHandler(CommandHandler handler, String commandName, CommandContext context) {
        try {
            handler.execute(context);
        } catch (Exception ex) {
            throw new RuntimeException("Command execution failed for: " + commandName, ex);
        }
    }

    private CompletableFuture<Void> executeMainThread(CommandHandler handler, String commandName, CommandContext context) {
        try {
            executeHandler(handler, commandName, context);
            return CompletableFuture.completedFuture(null);
        } catch (Exception ex) {
            return failedFuture(ex);
        }
    }

    private void logAsyncFailure(String commandName, Throwable ex) {
        LOG.error("Command {} failed", commandName, ex);
    }

    private static CompletableFuture<Void> failedFuture(Throwable ex) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        future.completeExceptionally(ex);
        return future;
    }
}
