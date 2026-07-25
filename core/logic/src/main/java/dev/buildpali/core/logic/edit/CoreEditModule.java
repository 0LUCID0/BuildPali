package dev.buildpali.core.logic.edit;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.brush.BrushRegistryImpl;
import dev.buildpali.core.logic.edit.brush.SphereBrush;
import dev.buildpali.core.logic.edit.mask.MaskRegistryImpl;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.BatchQueueImpl;
import dev.buildpali.core.logic.edit.operation.OperationExecutorImpl;
import dev.buildpali.core.logic.edit.pattern.PatternRegistryImpl;
import dev.buildpali.core.logic.edit.pattern.SingleBlockPattern;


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
    public PatternRegistryImpl createPatternRegistry() {
        return new PatternRegistryImpl();
    }

    /**
     * Creates a new MaskRegistry with default masks.
     */
    public MaskRegistryImpl createMaskRegistry() {
        return new MaskRegistryImpl();
    }

    /**
     * Creates a new BrushRegistry.
     */
    public BrushRegistryImpl createBrushRegistry() {
        return new BrushRegistryImpl();
    }

    /**
     * Creates a new OperationExecutor.
     */
    public OperationExecutorImpl createOperationExecutor() {
        return new OperationExecutorImpl();
    }

    /**
     * Creates a new BatchQueue for async batch operations.
     */
    public BatchQueueImpl createBatchQueue(
            Scheduler scheduler,
            WorldAccess worldAccess) {
        return new BatchQueueImpl(scheduler, worldAccess);
    }

    /**
     * Creates a new AsyncEditSession for buffered async editing.
     */
    public AsyncEditSession createAsyncEditSession(
            String sessionId,
            BatchQueue batchQueue) {
        return new AsyncEditSession(sessionId, batchQueue);
    }

    /**
     * Creates a simple single-block pattern.
     */
    public SingleBlockPattern createSingleBlockPattern(
            Block block) {
        return new SingleBlockPattern(block);
    }

    /**
     * Creates a sphere brush with given radius.
     */
    public SphereBrush createSphereBrush(double radius) {
        return new SphereBrush("sphere", (int) Math.round(radius));
    }
}

