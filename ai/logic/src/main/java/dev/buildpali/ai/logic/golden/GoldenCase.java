package dev.buildpali.ai.logic.golden;

import java.util.Collections;
import java.util.List;

/**
 * One golden case: a request a builder would type and the command forms that count as answering it on the first try.
 *
 * <p>A case is accepted when any one emitted command matches any one {@link Form}.</p>
 */
public final class GoldenCase {

    private final String id;
    private final String category;
    private final String intent;
    private final String context;
    private final List<Form> accept;

    public GoldenCase(String id, String category, String intent, String context, List<Form> accept) {
        this.id = id;
        this.category = category;
        this.intent = intent;
        this.context = context;
        this.accept = Collections.unmodifiableList(accept);
    }

    /** @return the unique case id, e.g. {@code set-01}. */
    public String id() { return id; }

    /** @return the job family the case belongs to (set, shape, clipboard, ...). */
    public String category() { return category; }

    /** @return the natural-language request sent to the model. */
    public String intent() { return intent; }

    /** @return the world context given with the request (player position, selection, clipboard). */
    public String context() { return context; }

    /** @return the accepted command forms, never empty. */
    public List<Form> accept() { return accept; }

    /**
     * An accepted command form: the command path tokens, then argument specs that must appear after it in this order
     * (other tokens may sit between them). An argument spec lists alternatives with {@code |}; {@code *} matches any
     * token, {@code x*} a token with that prefix, {@code ~x} a token containing x.
     */
    public static final class Form {
        private final List<String> path;
        private final List<String> args;

        public Form(List<String> path, List<String> args) {
            this.path = Collections.unmodifiableList(path);
            this.args = Collections.unmodifiableList(args);
        }

        /** @return the normalised command path, e.g. {@code [bp, edit, set]}. */
        public List<String> path() { return path; }

        /** @return the normalised argument specs in order. */
        public List<String> args() { return args; }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder(String.join(" ", path));
            for (String a : args) sb.append(' ').append(a);
            return sb.toString();
        }
    }
}
