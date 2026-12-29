package dev.buildpali.ai.logic.golden;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Scores a model's commands against golden cases, so first-try success is one number computed the same way each time.
 *
 * <p>Commands are compared after normalising: no leading {@code /}, lower case, no {@code minecraft:} namespace, no
 * surrounding backticks or quotes. A {@code /bp} command whose path is not in the given command reference counts as
 * invalid (an invented command), whether or not the case is accepted.</p>
 *
 * <p>Parts: normalising and form matching; reference paths and invalid commands; per-case result and summary.</p>
 */
public final class GoldenScorer {

    private static final List<String> NOT_BP = Arrays.asList("setblock", "fill", "clone", "@offset");

    /** Last word of a known path that takes no argument: a word typed after such a path is an unknown sub-command. */
    private static final String NO_ARGUMENTS = "";

    private final List<List<String>> knownPaths;

    /** @param knownPaths executable {@code /bp} command paths; empty skips the invalid-command check. */
    public GoldenScorer(Collection<List<String>> knownPaths) {
        this.knownPaths = new ArrayList<>(knownPaths);
    }

    /**
     * Reads command paths from reference lines such as {@code /bp edit set [<pattern>] [<opts>]}: the words before
     * the first argument. A line without arguments (a bare category such as {@code /bp edit}) is marked, so it does
     * not make every word after it look known.
     */
    public static List<List<String>> pathsFromReference(List<String> referenceLines) {
        List<List<String>> out = new ArrayList<>();
        for (String line : referenceLines) {
            List<String> path = new ArrayList<>();
            List<String> words = normalize(line);
            for (String t : words) {
                if (t.startsWith("<") || t.startsWith("[")) break;
                path.add(t);
            }
            if (path.isEmpty()) continue;
            if (path.size() == words.size()) path.add(NO_ARGUMENTS);
            out.add(path);
        }
        return out;
    }

    /** Splits a command line into normalised tokens. */
    public static List<String> normalize(String command) {
        if (command == null) return Collections.emptyList();
        String s = command.trim();
        while (s.startsWith("`") || s.startsWith("\"")) s = s.substring(1);
        while (s.endsWith("`") || s.endsWith("\"")) s = s.substring(0, s.length() - 1);
        s = s.trim();
        if (s.startsWith("/")) s = s.substring(1);
        s = s.toLowerCase(Locale.ROOT).replace("minecraft:", "").trim();
        if (s.isEmpty()) return Collections.emptyList();
        List<String> tokens = Arrays.asList(s.split("\\s+"));
        // the AI runner prefixes "@offset dx dy dz " to the command it anchors; score the command itself
        if (tokens.size() > 4 && tokens.get(0).equals("@offset")) {
            return normalize(String.join(" ", tokens.subList(4, tokens.size())));
        }
        return tokens;
    }

    /** @return whether the command tokens match the form: path as a prefix, then each arg spec in order. */
    public static boolean matches(GoldenCase.Form form, List<String> tokens) {
        List<String> path = form.path();
        if (tokens.size() < path.size() || !tokens.subList(0, path.size()).equals(path)) return false;
        int at = path.size();
        for (String spec : form.args()) {
            boolean found = false;
            while (at < tokens.size()) {
                if (argMatches(spec, tokens.get(at++))) { found = true; break; }
            }
            if (!found) return false;
        }
        return true;
    }

    /**
     * One spec against one token: alternatives with {@code |}, {@code *} for any token, {@code x*} for a prefix,
     * {@code ~x} for a token containing x (a block inside a mixed pattern).
     */
    static boolean argMatches(String spec, String token) {
        for (String alt : spec.split("\\|")) {
            if (alt.equals("*")) return true;
            if (alt.startsWith("~") && alt.length() > 1 && token.contains(alt.substring(1))) return true;
            if (alt.endsWith("*") && token.startsWith(alt.substring(0, alt.length() - 1))) return true;
            if (alt.equals(token)) return true;
        }
        return false;
    }

    /** @return whether a {@code /bp} command's path is unknown; vanilla commands and {@code @offset} never are. */
    public boolean isInvalid(List<String> tokens) {
        if (knownPaths.isEmpty() || tokens.isEmpty() || NOT_BP.contains(tokens.get(0))) return false;
        for (List<String> p : knownPaths) {
            int last = p.size() - 1;
            if (NO_ARGUMENTS.equals(p.get(last))) {
                if (tokens.equals(p.subList(0, last))) return false;
            } else if (tokens.size() > last && tokens.subList(0, last + 1).equals(p)) {
                return false;
            }
        }
        return true;
    }

    /** Scores one case against the commands the model emitted for it. */
    public CaseResult score(GoldenCase c, List<String> commands) {
        String matched = null;
        List<String> invalid = new ArrayList<>();
        for (String cmd : commands) {
            List<String> tokens = normalize(cmd);
            if (isInvalid(tokens)) invalid.add(cmd);
            if (matched != null) continue;
            for (GoldenCase.Form f : c.accept()) {
                if (matches(f, tokens)) { matched = cmd; break; }
            }
        }
        return new CaseResult(c.id(), c.category(), matched, invalid, commands.size());
    }

    /** Sums case results overall and per category, in first-seen category order. */
    public static Summary summarize(List<CaseResult> results) {
        Summary s = new Summary();
        for (CaseResult r : results) {
            s.total++;
            if (r.accepted()) s.accepted++;
            if (r.commandCount == 0) s.noCommand++;
            if (!r.invalid.isEmpty()) s.withInvalid++;
            int[] cat = s.byCategory.computeIfAbsent(r.category, k -> new int[2]);
            cat[1]++;
            if (r.accepted()) cat[0]++;
        }
        return s;
    }

    /** The outcome of one case. */
    public static final class CaseResult {
        private final String caseId;
        private final String category;
        private final String matched;
        private final List<String> invalid;
        private final int commandCount;

        CaseResult(String caseId, String category, String matched, List<String> invalid, int commandCount) {
            this.caseId = caseId;
            this.category = category;
            this.matched = matched;
            this.invalid = Collections.unmodifiableList(invalid);
            this.commandCount = commandCount;
        }

        public String caseId() { return caseId; }
        public String category() { return category; }
        public boolean accepted() { return matched != null; }
        /** @return the first command that matched an accept form, or null. */
        public String matched() { return matched; }
        /** @return the emitted {@code /bp} commands whose path does not exist. */
        public List<String> invalid() { return invalid; }
        public int commandCount() { return commandCount; }
    }

    /** Totals over a run. */
    public static final class Summary {
        private int total;
        private int accepted;
        private int noCommand;
        private int withInvalid;
        private final Map<String, int[]> byCategory = new LinkedHashMap<>();

        public int total() { return total; }
        public int accepted() { return accepted; }
        /** @return cases where the model emitted no command at all. */
        public int noCommand() { return noCommand; }
        /** @return cases where at least one emitted command does not exist. */
        public int withInvalid() { return withInvalid; }
        public double rate() { return total == 0 ? 0 : (double) accepted / total; }
        /** @return category to {accepted, total}. */
        public Map<String, int[]> byCategory() { return Collections.unmodifiableMap(byCategory); }
    }
}
