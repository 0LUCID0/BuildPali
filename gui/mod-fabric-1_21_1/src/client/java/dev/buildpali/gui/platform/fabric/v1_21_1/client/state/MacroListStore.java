package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.core.logic.command.macro.MacroStep;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The macros the server says this player can play, for the macro window: which there are, whose, and their steps. The
 * core client's receiver fills it (on join and after every change); the window changes a macro by command only.
 */
public final class MacroListStore {

    /** One macro: its name, and whether it is the player's own (otherwise a preset pack's). */
    public record Macro(String name, boolean own) {}

    private static volatile List<Macro> macros = List.of();
    private static volatile String recording;
    private static volatile Map<String, List<MacroStep>> steps = Map.of();

    private MacroListStore() {}

    /** Rows "own", "shared" or "recording", a tab, the name. */
    public static synchronized void setNames(List<String> rows) {
        List<Macro> now = new ArrayList<>();
        String going = null;
        for (String row : rows) {
            int tab = row.indexOf('\t');
            if (tab < 0) continue;
            String name = row.substring(tab + 1);
            if (row.startsWith("recording")) going = name;
            else now.add(new Macro(name, row.startsWith("own")));
        }
        macros = List.copyOf(now);
        recording = going;
    }

    /** The steps of {@code name} as written, "" for the macro being recorded. */
    public static synchronized void setSteps(String name, List<String> written) {
        Map<String, List<MacroStep>> now = new HashMap<>(steps);
        now.put(name, List.copyOf(MacroStep.all(written)));
        steps = now;
    }

    public static synchronized void clear() {
        macros = List.of();
        recording = null;
        steps = Map.of();
    }

    public static List<Macro> macros() {
        return macros;
    }

    /** The name of the macro being recorded; null without one. */
    public static String recording() {
        return recording;
    }

    public static List<MacroStep> steps(String name) {
        return steps.getOrDefault(name, List.of());
    }
}
