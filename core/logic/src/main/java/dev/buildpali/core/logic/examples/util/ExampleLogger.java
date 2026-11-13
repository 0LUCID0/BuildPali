package dev.buildpali.core.logic.examples.util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lightweight logger for example/demo classes.
 * Controlled by the "buildpali.examples" system property.
 */
public final class ExampleLogger {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-examples");

    private static final boolean ENABLED = Boolean.parseBoolean(
        System.getProperty("buildpali.examples", "true")
    );

    private ExampleLogger() {}

    public static void info(String message) {
        if (ENABLED) {
            LOG.info(message);
        }
    }

    public static void error(String message) {
        if (ENABLED) {
            LOG.error(message);
        }
    }
}