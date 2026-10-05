package dev.buildpali.core.platform.fabric.v1_21_1;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Initializes BuildPali Core with Fabric-specific implementations.
 */
public class BuildPaliCoreInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-core");
    private static volatile boolean initialized = false;

    public static synchronized void initialize() {
        if (initialized) {
            LOGGER.warn("BuildPaliCoreInitializer already initialized, skipping");
            return;
        }

        LOGGER.debug("Initializing BuildPali Core for Fabric 1.21.1...");

        try {
            // Register Fabric implementations as service providers
            initializeScheduler();
            initializeWorldAccess();
            initializePlayerMessenger();

            initialized = true;
            LOGGER.debug("BuildPali Core initialization complete!");
        } catch (Exception e) {
            LOGGER.error("Failed to initialize BuildPali Core", e);
            throw new RuntimeException("BuildPali Core initialization failed", e);
        }
    }

    /**
     * Initialize the Scheduler implementation.
     */
    private static void initializeScheduler() {
        LOGGER.debug("Initializing Scheduler...");
        // Scheduler will be lazily instantiated on demand
    }

    /**
     * Initialize the WorldAccess implementation.
     */
    private static void initializeWorldAccess() {
        LOGGER.debug("Initializing WorldAccess...");
        // WorldAccess will be bound to Minecraft world instances on demand
    }

    /**
     * Initialize the PlayerMessenger implementation.
     */
    private static void initializePlayerMessenger() {
        LOGGER.debug("Initializing PlayerMessenger...");
        // PlayerMessenger will be lazily instantiated on demand
    }

    public static boolean isInitialized() {
        return initialized;
    }
}

