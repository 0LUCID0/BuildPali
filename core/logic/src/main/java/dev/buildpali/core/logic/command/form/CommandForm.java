package dev.buildpali.core.logic.command.form;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * One command in the standard form: the path of words, the slots each with a registry type, and the options, with
 * one canonical line, so the same edit typed, clicked or sent by an AI compares and prints the same.
 *
 * <p>Options are kept by name (sorted), flags already expanded to {@code name=value}, so {@code -h seed=4} and
 * {@code seed=4 hollow=true} are one form.
 */
public final class CommandForm {

    /** One slot: its argument name, its registry type expression ({@code integer(1..256)}, {@code mask}) and its text. */
    public static final class Slot {
        private final String name;
        private final String type;
        private final String text;

        public Slot(String name, String type, String text) {
            this.name = Objects.requireNonNull(name);
            this.type = Objects.requireNonNull(type);
            this.text = Objects.requireNonNull(text);
        }

        public String name() { return name; }
        public String type() { return type; }
        public String text() { return text; }

        @Override public boolean equals(Object o) {
            if (!(o instanceof Slot)) return false;
            Slot s = (Slot) o;
            return name.equals(s.name) && type.equals(s.type) && text.equals(s.text);
        }
        @Override public int hashCode() { return Objects.hash(name, type, text); }
        @Override public String toString() { return name + ":" + type + "=" + text; }
    }

    private final List<String> path;
    private final List<Slot> slots;
    private final Map<String, String> options;

    public CommandForm(List<String> path, List<Slot> slots, Map<String, String> options) {
        this.path = Collections.unmodifiableList(new ArrayList<>(path));
        this.slots = Collections.unmodifiableList(new ArrayList<>(slots));
        this.options = Collections.unmodifiableMap(new TreeMap<>(options));
    }

    /** The command's words without the slots ({@code bp edit replace}). */
    public List<String> path() { return path; }

    /** The slots in the order the command takes them. */
    public List<Slot> slots() { return slots; }

    /** The options by name, flags expanded. */
    public Map<String, String> options() { return options; }

    /** The line that reads back to this form: path, slot texts, then options sorted by name. */
    public String canonical() {
        StringBuilder b = new StringBuilder(String.join(" ", path));
        for (Slot s : slots) b.append(' ').append(s.text());
        for (Map.Entry<String, String> o : options.entrySet()) b.append(' ').append(o.getKey()).append('=').append(o.getValue());
        return b.toString();
    }

    @Override public boolean equals(Object o) {
        if (!(o instanceof CommandForm)) return false;
        CommandForm f = (CommandForm) o;
        return path.equals(f.path) && slots.equals(f.slots) && options.equals(f.options);
    }
    @Override public int hashCode() { return Objects.hash(path, slots, options); }
    @Override public String toString() { return canonical(); }
}
