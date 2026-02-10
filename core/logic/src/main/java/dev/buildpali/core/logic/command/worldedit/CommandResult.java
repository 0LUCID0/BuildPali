package dev.buildpali.core.logic.command.worldedit;

/**
 * Result of a BuildPali command execution.
 * Contains success status and a message (error or description).
 */
public class CommandResult {
    private final boolean success;
    private final String message;

    public CommandResult(boolean success, String message) {
        this.success = success;
        this.message = message;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }

    @Override
    public String toString() {
        return (success ? "[SUCCESS] " : "[ERROR] ") + message;
    }
}
