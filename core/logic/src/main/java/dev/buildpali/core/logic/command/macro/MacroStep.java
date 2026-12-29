package dev.buildpali.core.logic.command.macro;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * One line of a macro: the command without {@code /bp}, and whether playing the macro runs it. In a file and in lists
 * a line that is off is written with {@code #} in front.
 */
public final class MacroStep {

    private static final String OFF = "#";

    private final String command;
    private final boolean enabled;

    public MacroStep(String command, boolean enabled) {
        this.command = command;
        this.enabled = enabled;
    }

    /**
     * Reads a written line: {@code /bp x}, {@code bp x} and {@code x} are the same, and any other line with a slash is a
     * command of the game's own ({@code /fill} is {@code run fill}, another mod's {@code //set} is {@code run /set}).
     */
    public static MacroStep of(String written) {
        String line = written.trim();
        boolean on = !line.startsWith(OFF);
        if (!on) line = line.substring(OFF.length()).trim();
        boolean slash = line.startsWith("/");
        if (slash) line = line.substring(1);
        if (line.equals("bp") || line.toLowerCase(Locale.ROOT).startsWith("bp ")) return new MacroStep(line.substring(2).trim(), on);
        return new MacroStep(slash ? "run " + line : line, on);
    }

    public static List<MacroStep> all(List<String> written) {
        List<MacroStep> out = new ArrayList<>(written.size());
        for (String line : written) out.add(of(line));
        return out;
    }

    public static List<String> written(List<MacroStep> steps) {
        List<String> out = new ArrayList<>(steps.size());
        for (MacroStep step : steps) out.add(step.written());
        return out;
    }

    public String command() {
        return command;
    }

    public boolean enabled() {
        return enabled;
    }

    public String written() {
        return enabled ? command : OFF + command;
    }

    public MacroStep on(boolean now) {
        return new MacroStep(command, now);
    }

    /** {@code steps} with the one at {@code from} standing at {@code to}, the others keeping their order (from 0). */
    public static List<MacroStep> moved(List<MacroStep> steps, int from, int to) {
        List<MacroStep> out = new ArrayList<>(steps);
        out.add(to, out.remove(from));
        return out;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof MacroStep && ((MacroStep) o).enabled == enabled && ((MacroStep) o).command.equals(command);
    }

    @Override
    public int hashCode() {
        return Objects.hash(command, enabled);
    }

    @Override
    public String toString() {
        return written();
    }
}
