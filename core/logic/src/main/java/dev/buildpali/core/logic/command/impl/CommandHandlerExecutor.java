package dev.buildpali.core.logic.command.impl;

import dev.buildpali.api.command.model.CommandContext;
import dev.buildpali.api.command.spi.CommandHandler;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Executes CommandHandlers with optional async support.
 */
public class CommandHandlerExecutor {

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
        CommandHandler handler = registry.getHandler(commandName);
        if (handler == null) {
            throw new IllegalArgumentException("No handler registered for command: " + commandName);
        }
        try {
            handler.execute(context);
        } catch (Exception ex) {
            throw new RuntimeException("Command execution failed for: " + commandName, ex);
        }
    }

    /**
     * Execute a command asynchronously based on its workload hint.
     */
    public CompletableFuture<Void> executeAsynchronous(String commandName, CommandContext context) {
        CommandHandler handler = registry.getHandler(commandName);
        if (handler == null) {
            CompletableFuture<Void> future = new CompletableFuture<>();
            future.completeExceptionally(
                    new IllegalArgumentException("No handler registered for command: " + commandName)
            );
            return future;
        }

        CommandHandler.WorkloadHint hint = handler.getWorkloadHint();

        if (hint == CommandHandler.WorkloadHint.MAIN_THREAD_ONLY) {
            try {
                handler.execute(context);
                return CompletableFuture.completedFuture(null);
            } catch (Exception ex) {
                CompletableFuture<Void> future = new CompletableFuture<>();
                future.completeExceptionally(ex);
                return future;
            }
        }

        return CompletableFuture.runAsync(() -> {
            try {
                handler.execute(context);
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        }, asyncExecutor);
    }
}
