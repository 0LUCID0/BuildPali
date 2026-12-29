package dev.buildpali.api.command.syntax;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Pre-execution validation contract for {@code /bp} command lines and multi-step plans with {@code $var}/{@code $calc} substitution.
 */
public final class CommandValidation {

    /** Validates a single command line against a live dispatcher/source without executing it. */
    public interface Validator {
        Result validate(Object dispatcher, Object source, String line);
    }

    /** Reads and runs a line as the game does one that is typed: the caller's variables put in, once per {@code for=} turn. */
    public interface LineRunner {
        /** The lines that run for {@code line}; throws an {@link dev.buildpali.api.msg.InputException} when one cannot be filled. */
        List<String> lines(Object source, String line);

        /** Runs {@code line}: the command's result, summed over the lines; a refusal is told to {@code source}. */
        int run(Object source, String line) throws Exception;
    }

    /** Validation result for one command line, carrying exact error offset, expected tokens, and a fix example. */
    public static final class Result {
        public final boolean valid;
        public final String command;
        public final int position;
        public final String message;
        public final List<String> expected;
        public final String example;

        private Result(boolean valid, String command, int position, String message, List<String> expected, String example) {
            this.valid = valid;
            this.command = command == null ? "" : command;
            this.position = position;
            this.message = message == null ? "" : message;
            this.expected = expected == null ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<String>(expected));
            this.example = example == null ? "" : example;
        }

        public static Result ok(String command) {
            return new Result(true, command, -1, "", Collections.<String>emptyList(), "");
        }

        public static Result fail(String command, int position, String message, List<String> expected, String example) {
            return new Result(false, command, position, message, expected, example);
        }

        /** Concise one-line diagnostic with position, expected values, and an example when available. */
        public String formatError() {
            if (valid) return "";
            StringBuilder sb = new StringBuilder(message.isEmpty() ? "Invalid command" : message);
            if (position >= 0) sb.append(" at col ").append(position + 1);
            if (!expected.isEmpty()) {
                sb.append(" (expected: ");
                int limit = Math.min(8, expected.size());
                for (int i = 0; i < limit; i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(expected.get(i));
                }
                if (expected.size() > limit) sb.append(", ...");
                sb.append(')');
            }
            if (!example.isEmpty()) sb.append(" (example: ").append(example).append(')');
            return sb.toString();
        }
    }

    /** Per-step validation outcome inside a multi-step plan. */
    public static final class StepResult {
        public final int index;
        public final String rawCommand;
        public final String resolvedCommand;
        public final Result validation;

        public StepResult(int index, String rawCommand, String resolvedCommand, Result validation) {
            this.index = index;
            this.rawCommand = rawCommand;
            this.resolvedCommand = resolvedCommand;
            this.validation = validation;
        }
    }

    /** Aggregate validation result for a multi-step plan (origin, variables, and steps). */
    public static final class PlanResult {
        public final boolean valid;
        public final List<StepResult> steps;
        public final List<String> errors;

        public PlanResult(boolean valid, List<StepResult> steps, List<String> errors) {
            this.valid = valid;
            this.steps = Collections.unmodifiableList(new ArrayList<StepResult>(steps));
            this.errors = Collections.unmodifiableList(new ArrayList<String>(errors));
        }
    }

    private static volatile Validator validator;
    private static volatile ValueTemplate.Formula formula;
    private static volatile LineRunner lineRunner;

    private CommandValidation() {}

    /** Registered once by the platform module to validate {@code /bp} lines against Brigadier and {@code OptionsArgument}. */
    public static void setValidator(Validator v) {
        validator = v;
    }

    /** Registers the formula layer that {@code $calc(...)} calls; without one it is refused. */
    public static void setFormula(ValueTemplate.Formula f) {
        formula = f;
    }

    /** Registered once by the platform module: who runs a line past the game's own command entry runs it with this. */
    public static void setLineRunner(LineRunner r) {
        lineRunner = r;
    }

    /** Runs {@code line} for {@code source} as if it had been typed (see {@link LineRunner#run}). */
    public static int run(Object source, String line) throws Exception {
        LineRunner r = lineRunner;
        if (r == null) throw new IllegalStateException("No command runner is registered");
        return r.run(source, line);
    }

    /** The lines {@code line} becomes once its variables are filled; itself without a runner. */
    public static List<String> lines(Object source, String line) {
        LineRunner r = lineRunner;
        return r == null ? Collections.singletonList(line) : r.lines(source, line);
    }

    public static boolean isAvailable() {
        return validator != null;
    }

    /** Validates {@code line}, its variables filled, through the platform validator without running it. */
    public static Result validate(Object dispatcher, Object source, String line) {
        Validator v = validator;
        if (v == null || dispatcher == null) {
            return Result.fail(line == null ? "" : line.trim(), 0,
                "Command validator unavailable", Collections.<String>emptyList(), "/bp help");
        }
        List<String> lines = Collections.singletonList(line);
        try {
            LineRunner r = lineRunner;
            if (r != null && line != null) lines = r.lines(source, line);
        } catch (dev.buildpali.api.msg.InputException e) {
            return Result.fail(line.trim(), -1, e.getMessage(), Collections.<String>emptyList(), "");
        }
        Result result = null;
        for (String each : lines) {
            result = v.validate(dispatcher, source, each);
            if (!result.valid) return result;
        }
        // the caller goes on with its own line: a filled one would be filled a second time
        return !lines.equals(Collections.singletonList(line)) ? Result.ok(line.trim()) : result;
    }

    /** The names of a plan: the origin's, then each variable once its own value is known. */
    private static final class PlanScope implements ValueTemplate.Scope {
        final Map<String, String> values = new LinkedHashMap<String, String>();

        @Override
        public String value(String name) {
            return values.get(name);
        }

        @Override
        public Collection<String> names() {
            return values.keySet();
        }

        @Override
        public boolean optionalPlaces() {
            return true;
        }
    }

    /**
     * Fills {@code steps} from {@code origin} and {@code vars} with {@link ValueTemplate}, validating each resulting line
     * with {@code lineValidator}. A variable's value is a template too; it sees the origin and
     * the variables before it, and no name can be given a second value.
     */
    public static PlanResult validatePlan(int[] origin, Map<String, String> vars, List<String> steps,
                                          Function<String, Result> lineValidator) {
        List<String> errors = new ArrayList<String>();
        List<StepResult> stepResults = new ArrayList<StepResult>();
        ValueTemplate.Formula f = formula;
        PlanScope scope = new PlanScope();
        if (origin != null && origin.length == 3) {
            scope.values.put("origin", origin[0] + "," + origin[1] + "," + origin[2]);
            scope.values.put("ox", String.valueOf(origin[0]));
            scope.values.put("oy", String.valueOf(origin[1]));
            scope.values.put("oz", String.valueOf(origin[2]));
        }

        if (vars != null) {
            for (Map.Entry<String, String> entry : vars.entrySet()) {
                String name = entry.getKey() == null ? "" : entry.getKey().trim();
                String raw = entry.getValue() == null ? "" : entry.getValue().trim();
                try {
                    ValueTemplate.requireFree(name);
                    if (scope.values.containsKey(name)) {
                        errors.add("Variable '" + name + "' already has a value");
                        continue;
                    }
                    String calculation = raw.startsWith("=") ? ValueTemplate.asCalculation(raw.substring(1), scope, f) : null;
                    if (calculation != null) {
                        errors.add("Variable '" + name + "': write it " + calculation);
                        continue;
                    }
                    scope.values.put(name, ValueTemplate.fill(raw, scope, f));
                } catch (RuntimeException e) {
                    errors.add("Variable '" + name + "': " + e.getMessage());
                }
            }
        }

        List<String> expectedVars = new ArrayList<String>(scope.values.size());
        for (String k : scope.values.keySet()) expectedVars.add("$" + k);

        if (steps == null || steps.isEmpty()) {
            errors.add("Plan must include at least one step");
            return new PlanResult(false, stepResults, errors);
        }

        boolean allValid = errors.isEmpty();
        for (int i = 0; i < steps.size(); i++) {
            String rawStep = steps.get(i) == null ? "" : steps.get(i).trim();
            String line;
            try {
                // the line goes back in as a command, where a plain $ is written $$ again
                line = ValueTemplate.escape(ValueTemplate.fill(rawStep, scope, f));
            } catch (ValueTemplate.TemplateException e) {
                Result fail = Result.fail(rawStep, e.position(), e.getMessage(), expectedVars, "");
                stepResults.add(new StepResult(i, rawStep, rawStep, fail));
                allValid = false;
                continue;
            }
            Result vr = lineValidator != null ? lineValidator.apply(line) : Result.ok(line);
            stepResults.add(new StepResult(i, rawStep, line, vr));
            if (!vr.valid) allValid = false;
        }
        return new PlanResult(allValid, stepResults, errors);
    }
}
