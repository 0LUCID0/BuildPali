package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.CancellationToken;
import dev.buildpali.api.edit.operation.OperationContext;

/**
 * Internal extension of OperationContext exposing the CancellationToken.
 */
public interface OperationContextInternal extends OperationContext {
    CancellationToken getCancellationToken();
}

