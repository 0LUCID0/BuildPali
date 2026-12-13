package dev.buildpali.core.logic.command.form;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The typed command list of a live command tree ({@code bp edit replace <from:mask> <to:pattern> <opts:options>}),
 * reachable from modules that cannot see the platform's command code (the ai module reads it through here).
 *
 * <p>The platform module sets the reader at start ({@code FormReader.signatures}); the dispatcher is passed as an
 * Object because this module does not depend on Brigadier.
 */
public final class CommandCatalog {

    private CommandCatalog() {}

    private static final Pattern ARG = Pattern.compile("<([^:>]+):([^>]+)>");
    private static volatile Function<Object, List<String>> reader;

    /** One argument of a command: its name and its registry type expression. */
    public static final class Arg {
        public final String name;
        public final String type;

        Arg(String name, String type) {
            this.name = name;
            this.type = type;
        }
    }

    /** One command that runs: its words and its typed arguments, in order. */
    public static final class Signature {
        public final List<String> path;
        public final List<Arg> args;

        Signature(List<String> path, List<Arg> args) {
            this.path = Collections.unmodifiableList(path);
            this.args = Collections.unmodifiableList(args);
        }

        /** The words joined ({@code bp edit replace}). */
        public String pathText() {
            return String.join(" ", path);
        }
    }

    /** Set by the platform module: reads a command dispatcher's {@code bp} tree into typed lines. */
    public static void setReader(Function<Object, List<String>> r) {
        reader = r;
    }

    /** The typed lines of {@code dispatcher}, or empty when no platform module set a reader. */
    public static List<String> typedLines(Object dispatcher) {
        Function<Object, List<String>> r = reader;
        return r == null || dispatcher == null ? Collections.<String>emptyList() : r.apply(dispatcher);
    }

    /** Splits a typed line: words before the first argument are the path; an argument shows as {@code <name:type>}. */
    public static Signature parse(String line) {
        List<String> path = new ArrayList<>();
        List<Arg> args = new ArrayList<>();
        Matcher m = ARG.matcher(line);
        int at = 0;
        while (m.find()) {
            words(line.substring(at, m.start()), path, args);
            args.add(new Arg(m.group(1), m.group(2)));
            at = m.end();
        }
        words(line.substring(at), path, args);
        return new Signature(path, args);
    }

    /** Plain words go to the path until the first argument, and after it as literal words among the arguments. */
    private static void words(String text, List<String> path, List<Arg> args) {
        for (String w : text.trim().split("\\s+")) {
            if (w.isEmpty()) continue;
            if (args.isEmpty()) path.add(w);
            else args.add(new Arg(w, "literal"));
        }
    }
}
