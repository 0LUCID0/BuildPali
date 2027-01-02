package dev.buildpali.core.logic.command.worldedit;

/**
 * Result of a BuildPali command execution.
 * Contains success status, message, and optional selection update for -s flag.
 */
public class CommandResult {
    private final boolean success;
    private final String message;
    private int historySteps;

    /** Number of completed history steps, negative for undo and positive for redo. */
    public int historySteps() { return historySteps; }

    public CommandResult withHistorySteps(int steps) {
        historySteps = steps;
        return this;
    }
    /** A refusal's lang key and its named values (name, value, ...): the platform translates it; null for plain text. */
    private String key = null;
    private Object[] args = new Object[0];
    /** A second note after the first; null for none. */
    private CommandResult also = null;

    /** Optional: new pos1 for selection update (e.g. move -s). [x, y, z] or null. */
    private int[] newPos1 = null;
    /** Optional: new pos2 for selection update (e.g. move -s). [x, y, z] or null. */
    private int[] newPos2 = null;

    public CommandResult(boolean success, String message) {
        this.success = success;
        this.message = message;
    }

    /** Create result with selection update for -s flag commands. */
    public CommandResult(boolean success, String message, int[] newPos1, int[] newPos2) {
        this.success = success;
        this.message = message;
        this.newPos1 = newPos1;
        this.newPos2 = newPos2;
    }

    /** A success with a note the platform shows translated after it: {@code key} with its named values. */
    public static CommandResult noted(String message, String key, Object... args) {
        CommandResult r = new CommandResult(true, message);
        r.key = key;
        r.args = args;
        return r;
    }

    /** This, with one more note after it. */
    public CommandResult and(CommandResult note) {
        this.also = note;
        return this;
    }

    /** A refusal the platform shows translated: {@code key} with its named values, as AliasArgs.Result does. */
    public static CommandResult refused(String key, Object... args) {
        StringBuilder text = new StringBuilder(key);
        for (int i = 0; i + 1 < args.length; i += 2) text.append(' ').append(args[i]).append('=').append(args[i + 1] instanceof Throwable
            ? ((Throwable) args[i + 1]).getMessage() : args[i + 1]);
        CommandResult r = new CommandResult(false, text.toString());
        r.key = key;
        r.args = args;
        return r;
    }

    public boolean isSuccess() { return success; }
    public String getKey() { return key; }
    public Object[] getArgs() { return args; }
    public CommandResult getAlso() { return also; }
    public String getMessage() { return message; }

    /** Returns true if this result includes a selection position update. */
    public boolean hasSelectionUpdate() { return newPos1 != null && newPos2 != null; }
    public int[] getNewPos1() { return newPos1; }
    public int[] getNewPos2() { return newPos2; }

    @Override
    public String toString() {
        return (success ? "[SUCCESS] " : "[ERROR] ") + message;
    }
}
