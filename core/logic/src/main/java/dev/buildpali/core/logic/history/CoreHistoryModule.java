package dev.buildpali.core.logic.history;
import dev.buildpali.api.io.WorldAccess;


/**
 * Main facade for the history system in core:logic.
 * Provides unified access to EditSession and HistoryService.
 */
public final class CoreHistoryModule {

    private static final CoreHistoryModule INSTANCE = new CoreHistoryModule();

    private CoreHistoryModule() {
        // private constructor for singleton
    }

    public static CoreHistoryModule getInstance() {
        return INSTANCE;
    }

    /**
     * Creates a new EditSession for a given description and world.
     */
    public EditSessionImpl createEditSession(
            String description,
            WorldAccess world) {
        return new EditSessionImpl(description, world, "default");
    }

    /**
     * Creates a new HistoryService with default max history size (256).
     */
    public HistoryServiceImpl createHistoryService() {
        return createHistoryService(256);
    }

    /**
     * Creates a new HistoryService with custom max history size.
     */
    public HistoryServiceImpl createHistoryService(int maxHistorySize) {
        return new HistoryServiceImpl(maxHistorySize);
    }
}

