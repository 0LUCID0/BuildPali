package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.CancellationToken;
import dev.buildpali.api.edit.operation.Operation;
import dev.buildpali.api.edit.operation.OperationContext;

/**
 * Convenience base class for operations that track step counts.
 */
public abstract class BaseOperation implements Operation {

    protected long estimatedWork = -1;
    protected long completedWork = 0;

    @Override
    public long getEstimatedWork() {
        return estimatedWork;
    }

    @Override
    public boolean isComplete() {
        return completedWork >= estimatedWork && estimatedWork >= 0;
    }

    @Override
    public void step(OperationContext ctx, CancellationToken token) throws Exception {
        doStep(ctx, token);
        completedWork++;
    }

    protected abstract void doStep(OperationContext ctx, CancellationToken token) throws Exception;
}
