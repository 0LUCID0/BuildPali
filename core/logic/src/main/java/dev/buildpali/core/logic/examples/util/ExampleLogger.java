package dev.buildpali.core.logic.examples.util;

/**
 * Lightweight logger for example/demo classes.
 * Controlled by the "buildpali.examples" system property.
 */
public final class ExampleLogger {

    private static final boolean ENABLED = Boolean.parseBoolean(
        System.getProperty("buildpali.examples", "true")
    );

    private ExampleLogger() {}

    public static void info(String message) {
        if (ENABLED) {
            System.out.println(message);
        }
    }

    public static void error(String message) {
        if (ENABLED) {
            System.err.println(message);
        }
    }
}