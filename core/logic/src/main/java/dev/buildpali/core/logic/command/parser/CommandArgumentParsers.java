package dev.buildpali.core.logic.command.parser;

/**
 * Shared parsing helpers for command arguments.
 */
public final class CommandArgumentParsers {

    private CommandArgumentParsers() {}

    public static boolean parseBoolean(String raw) {
        String lowerValue = raw.toLowerCase(java.util.Locale.ROOT);
        switch (lowerValue) {
            case "true":
            case "yes":
            case "y":
            case "1":
                return true;
            case "false":
            case "no":
            case "n":
            case "0":
                return false;
            default:
                throw new IllegalArgumentException("Invalid boolean value: " + raw);
        }
    }
}