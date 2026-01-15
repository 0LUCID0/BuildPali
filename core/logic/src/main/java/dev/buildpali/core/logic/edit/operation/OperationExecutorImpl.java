package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.CancellationToken;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.Operation;
import dev.buildpali.api.edit.operation.OperationContext;
import dev.buildpali.api.edit.operation.OperationExecutor;
import dev.buildpali.api.edit.operation.OperationProgressListener;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * SPI implementation of OperationExecutor.
 * Executes operations with async support and progress tracking.
 */
public class OperationExecutorImpl implements OperationExecutor {

    @Override
    public CompletableFuture<Void> execute(Operation operation,
                                           OperationContext context,
                                           OperationProgressListener listener) {
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(listener, "listener");

        Scheduler scheduler = context.getScheduler();
        CancellationToken token = extractToken(context);

        return scheduler.runAsyncCpu(() -> {
            try {
                long total = operation.getEstimatedWork();
                listener.onProgress(operation.getId(), 0, total);
                long completed = 0;
                while (!operation.isComplete()) {
                    if (token.isCancellationRequested()) {
                        throw new InterruptedException("Operation cancelled: " + token.getReason());
                    }
                    operation.step(context, token);
                    completed++;
                    listener.onProgress(operation.getId(), completed, total);
                }
                listener.onCompleted(operation.getId());
            } catch (Exception ex) {
                listener.onFailed(operation.getId(), ex);
                throw new RuntimeException(ex);
            }
        });
    }

    private CancellationToken extractToken(OperationContext context) {
        if (context instanceof OperationContextInternal) {
            OperationContextInternal internal = (OperationContextInternal) context;
            return internal.getCancellationToken();
        }
        throw new IllegalStateException("OperationContext must expose CancellationToken via OperationContextInternal");
    }
}
