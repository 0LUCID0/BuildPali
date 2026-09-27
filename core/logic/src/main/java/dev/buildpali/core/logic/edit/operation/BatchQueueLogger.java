package dev.buildpali.core.logic.edit.operation;

final class BatchQueueLogger {

    final boolean debugEnabled = Boolean.parseBoolean(System.getProperty("buildpali.debug", "false"));

    private void log(String level, String message) {
        System.out.println(level + ": " + message);
    }

    void debug(String message) {
        if (debugEnabled) log("DEBUG", message);
    }

    void info(String message) {
        log("INFO", message);
    }

    void error(String message, Throwable throwable) {
        System.err.println("ERROR: " + message);
        if (throwable != null) throwable.printStackTrace(System.err);
    }
}
