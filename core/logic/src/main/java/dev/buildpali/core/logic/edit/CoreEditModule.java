package dev.buildpali.core.logic.edit;

/**
 * Main facade for the edit system in core:logic.
 * Provides unified access to pattern, mask, brush, and operation registries.
 */
public final class CoreEditModule {

    private static final CoreEditModule INSTANCE = new CoreEditModule();

    private CoreEditModule() {
        // private constructor for singleton
    }

    public static CoreEditModule getInstance() {
        return INSTANCE;
    }

    /**
     * Creates a new PatternRegistry.
     */
    public dev.buildpali.core.logic.edit.pattern.PatternRegistryImpl createPatternRegistry() {
        return new dev.buildpali.core.logic.edit.pattern.PatternRegistryImpl();
    }

    /**
     * Creates a new MaskRegistry with default masks.
     */
    public dev.buildpali.core.logic.edit.mask.MaskRegistryImpl createMaskRegistry() {
        return new dev.buildpali.core.logic.edit.mask.MaskRegistryImpl();
    }

    /**
     * Creates a new BrushRegistry.
     */
    public dev.buildpali.core.logic.edit.brush.BrushRegistryImpl createBrushRegistry() {
        return new dev.buildpali.core.logic.edit.brush.BrushRegistryImpl();
    }

    /**
     * Creates a new OperationExecutor.
     */
    public dev.buildpali.core.logic.edit.operation.OperationExecutorImpl createOperationExecutor() {
        return new dev.buildpali.core.logic.edit.operation.OperationExecutorImpl();
    }

    /**
     * Creates a new BatchQueue for async batch operations.
     */
    public dev.buildpali.core.logic.edit.operation.BatchQueueImpl createBatchQueue(
            dev.buildpali.api.concurrency.Scheduler scheduler,
            dev.buildpali.api.io.WorldAccess worldAccess) {
        return new dev.buildpali.core.logic.edit.operation.BatchQueueImpl(scheduler, worldAccess);
    }

    /**
     * Creates a new AsyncEditSession for buffered async editing.
     */
    public dev.buildpali.core.logic.edit.operation.AsyncEditSession createAsyncEditSession(
            String sessionId,
            dev.buildpali.api.edit.operation.BatchQueue batchQueue) {
        return new dev.buildpali.core.logic.edit.operation.AsyncEditSession(sessionId, batchQueue);
    }

    /**
     * Creates a simple single-block pattern.
     */
    public dev.buildpali.core.logic.edit.pattern.SingleBlockPattern createSingleBlockPattern(
            dev.buildpali.api.world.Block block) {
        return new dev.buildpali.core.logic.edit.pattern.SingleBlockPattern(block);
    }

    /**
     * Creates a sphere brush with given radius.
     */
    public dev.buildpali.core.logic.edit.brush.SphereBrush createSphereBrush(double radius) {
        return new dev.buildpali.core.logic.edit.brush.SphereBrush("sphere", (int) Math.round(radius));
    }
}

