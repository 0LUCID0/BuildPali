package dev.buildpali.api.command.syntax;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pre-execution validation contract for {@code /bp} command lines and multi-step plans with {@code $var}/{@code $calc} substitution.
 */
public final class CommandValidation {

    /** Validates a single command line against a live dispatcher/source without executing it. */
    public interface Validator {
        Result validate(Object dispatcher, Object source, String line);
    }

    /** Evaluates an arithmetic expression against an anchor coordinate {@code (x, y, z)}. */
    public interface ExprEvaluator {
        double evaluate(String expr, double x, double y, double z);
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

    private static final Pattern VAR_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern VAR_REF = Pattern.compile("\\$([A-Za-z_][A-Za-z0-9_]*)");

    private static volatile Validator validator;
    private static volatile ExprEvaluator exprEvaluator;

    private CommandValidation() {}

    /** Registered once by the platform module to validate {@code /bp} lines against Brigadier and {@code OptionsArgument}. */
    public static void setValidator(Validator v) {
        validator = v;
    }

    /** Registers a custom expression evaluator (for example {@code ExpressionParser}); null restores the built-in arithmetic fallback. */
    public static void setExprEvaluator(ExprEvaluator e) {
        exprEvaluator = e;
    }

    public static boolean isAvailable() {
        return validator != null;
    }

    /** Validates {@code line} through the platform validator without running it. */
    public static Result validate(Object dispatcher, Object source, String line) {
        Validator v = validator;
        if (v == null || dispatcher == null) {
            return Result.fail(line == null ? "" : line.trim(), 0,
                "Command validator unavailable", Collections.<String>emptyList(), "/bp help");
        }
        return v.validate(dispatcher, source, line);
    }

    /**
     * Resolves {@code origin} + {@code vars} (including {@code =expr} assignments) and {@code $var}/{@code $calc(...)}
     * placeholders in {@code steps}, validating each resulting line with {@code lineValidator}.
     */
    public static PlanResult validatePlan(int[] origin, Map<String, String> vars, List<String> steps,
                                          Function<String, Result> lineValidator) {
        List<String> errors = new ArrayList<String>();
        List<StepResult> stepResults = new ArrayList<StepResult>();
        double ox = 0.0, oy = 64.0, oz = 0.0;
        Map<String, String> resolvedVars = new LinkedHashMap<String, String>();
        if (origin != null && origin.length == 3) {
            ox = origin[0];
            oy = origin[1];
            oz = origin[2];
            resolvedVars.put("origin", origin[0] + "," + origin[1] + "," + origin[2]);
            resolvedVars.put("ox", String.valueOf(origin[0]));
            resolvedVars.put("oy", String.valueOf(origin[1]));
            resolvedVars.put("oz", String.valueOf(origin[2]));
        }

        if (vars != null) {
            for (Map.Entry<String, String> entry : vars.entrySet()) {
                String name = entry.getKey() == null ? "" : entry.getKey().trim();
                if (!VAR_NAME.matcher(name).matches()) {
                    errors.add("Invalid plan variable name: '" + name + "'");
                    continue;
                }
                String rawVal = entry.getValue() == null ? "" : entry.getValue().trim();
                Substitution sub = substitute(rawVal, resolvedVars, ox, oy, oz);
                if (sub.error != null) {
                    errors.add("Variable '" + name + "': " + sub.error);
                    continue;
                }
                String val = sub.value;
                if (val.startsWith("=")) {
                    try {
                        double evaluated = evalExpr(val.substring(1).trim(), ox, oy, oz);
                        if (Double.isNaN(evaluated) || Double.isInfinite(evaluated)) {
                            errors.add("Variable '" + name + "' evaluated to non-finite number");
                            continue;
                        }
                        val = formatNumber(evaluated);
                    } catch (RuntimeException e) {
                        errors.add("Variable '" + name + "' expression error: " + e.getMessage());
                        continue;
                    }
                }
                resolvedVars.put(name, val);
            }
        }

        List<String> expectedVars = new ArrayList<String>(resolvedVars.size());
        for (String k : resolvedVars.keySet()) expectedVars.add("$" + k);

        if (steps == null || steps.isEmpty()) {
            errors.add("Plan must include at least one step");
            return new PlanResult(false, stepResults, errors);
        }

        boolean allValid = errors.isEmpty();
        for (int i = 0; i < steps.size(); i++) {
            String rawStep = steps.get(i) == null ? "" : steps.get(i).trim();
            Substitution sub = substitute(rawStep, resolvedVars, ox, oy, oz);
            if (sub.error != null) {
                Result fail = Result.fail(rawStep, sub.errorPos, sub.error, expectedVars, "");
                stepResults.add(new StepResult(i, rawStep, sub.value, fail));
                allValid = false;
                continue;
            }
            Result vr = lineValidator != null ? lineValidator.apply(sub.value) : Result.ok(sub.value);
            stepResults.add(new StepResult(i, rawStep, sub.value, vr));
            if (!vr.valid) allValid = false;
        }
        return new PlanResult(allValid, stepResults, errors);
    }

    private static double evalExpr(String expr, double ox, double oy, double oz) {
        ExprEvaluator custom = exprEvaluator;
        if (custom != null) {
            return custom.evaluate(expr, ox, oy, oz);
        }
        return new ArithmeticParser(expr, ox, oy, oz).parseAll();
    }

    private static final class Substitution {
        final String value;
        final String error;
        final int errorPos;

        Substitution(String value, String error, int errorPos) {
            this.value = value;
            this.error = error;
            this.errorPos = errorPos;
        }
    }

    private static Substitution substitute(String raw, Map<String, String> vars, double ox, double oy, double oz) {
        if (raw == null || raw.isEmpty()) return new Substitution("", null, -1);
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < raw.length()) {
            if (raw.regionMatches(true, i, "$calc(", 0, 6)) {
                int startExpr = i + 6;
                int close = findMatchingParen(raw, startExpr);
                if (close < 0) {
                    return new Substitution(raw, "Unclosed $calc(...) expression", i);
                }
                String inner = raw.substring(startExpr, close);
                Substitution innerSub = substituteVarsOnly(inner, vars, i + 6);
                if (innerSub.error != null) return innerSub;
                try {
                    double v = evalExpr(innerSub.value, ox, oy, oz);
                    if (Double.isNaN(v) || Double.isInfinite(v)) {
                        return new Substitution(raw, "$calc(" + inner + ") produced non-finite value", i);
                    }
                    out.append(formatNumber(v));
                } catch (RuntimeException e) {
                    return new Substitution(raw, "Invalid $calc(...) expression: " + e.getMessage(), i);
                }
                i = close + 1;
                continue;
            }
            if (raw.charAt(i) == '$') {
                Matcher m = VAR_REF.matcher(raw);
                if (m.find(i) && m.start() == i) {
                    String name = m.group(1);
                    if (!vars.containsKey(name)) {
                        return new Substitution(raw, "Undefined plan variable $" + name, i);
                    }
                    out.append(vars.get(name));
                    i = m.end();
                    continue;
                }
            }
            out.append(raw.charAt(i));
            i++;
        }
        return new Substitution(out.toString(), null, -1);
    }

    private static Substitution substituteVarsOnly(String raw, Map<String, String> vars, int offset) {
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < raw.length()) {
            if (raw.charAt(i) == '$') {
                Matcher m = VAR_REF.matcher(raw);
                if (m.find(i) && m.start() == i) {
                    String name = m.group(1);
                    if (!vars.containsKey(name)) {
                        return new Substitution(raw, "Undefined plan variable $" + name, offset + i);
                    }
                    out.append(vars.get(name));
                    i = m.end();
                    continue;
                }
            }
            out.append(raw.charAt(i));
            i++;
        }
        return new Substitution(out.toString(), null, -1);
    }

    private static int findMatchingParen(String s, int afterOpen) {
        int depth = 1;
        for (int i = afterOpen; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') depth++;
            else if (c == ')') {
                depth--;
                if (depth == 0) return i;
            }
        }
        return -1;
    }

    private static String formatNumber(double value) {
        if (Math.abs(value - Math.rint(value)) < 1e-9 && Math.abs(value) <= Long.MAX_VALUE / 2.0) {
            return String.valueOf((long) Math.rint(value));
        }
        return String.format(Locale.ROOT, "%.4f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    /** Built-in Java 8 arithmetic fallback ({@code + - * / ** ()} and {@code x/y/z/ox/oy/oz}) when no evaluator hook is set. */
    private static final class ArithmeticParser {
        private final String s;
        private final double ox, oy, oz;
        private int pos = -1;
        private int ch;

        ArithmeticParser(String s, double ox, double oy, double oz) {
            this.s = s == null ? "" : s;
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
            next();
        }

        private void next() {
            ch = (++pos < s.length()) ? s.charAt(pos) : -1;
        }

        private boolean eat(int c) {
            while (ch == ' ' || ch == '\t') next();
            if (ch == c) {
                next();
                return true;
            }
            return false;
        }

        double parseAll() {
            double v = parseExpr();
            while (ch == ' ' || ch == '\t') next();
            if (pos < s.length()) throw new IllegalArgumentException("Unexpected character '" + (char) ch + "'");
            return v;
        }

        private double parseExpr() {
            double v = parseTerm();
            while (true) {
                if (eat('+')) v += parseTerm();
                else if (eat('-')) v -= parseTerm();
                else return v;
            }
        }

        private double parseTerm() {
            double v = parsePower();
            while (true) {
                if (eat('*')) {
                    if (ch == '*') {
                        pos--;
                        ch = '*';
                        return v;
                    }
                    v *= parsePower();
                } else if (eat('/')) {
                    double d = parsePower();
                    if (d == 0.0) throw new IllegalArgumentException("Division by zero");
                    v /= d;
                } else {
                    return v;
                }
            }
        }

        private double parsePower() {
            double v = parseUnary();
            while (true) {
                while (ch == ' ' || ch == '\t') next();
                if (ch == '*' && pos + 1 < s.length() && s.charAt(pos + 1) == '*') {
                    next();
                    next();
                    v = Math.pow(v, parseUnary());
                } else {
                    return v;
                }
            }
        }

        private double parseUnary() {
            if (eat('+')) return parseUnary();
            if (eat('-')) return -parseUnary();
            return parseFactor();
        }

        private double parseFactor() {
            while (ch == ' ' || ch == '\t') next();
            if (eat('(')) {
                double v = parseExpr();
                if (!eat(')')) throw new IllegalArgumentException("Missing ')'");
                return v;
            }
            int start = pos;
            if ((ch >= '0' && ch <= '9') || ch == '.') {
                while ((ch >= '0' && ch <= '9') || ch == '.') next();
                return Double.parseDouble(s.substring(start, pos));
            }
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || ch == '_') {
                while ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9') || ch == '_') next();
                String name = s.substring(start, pos).toLowerCase(Locale.ROOT);
                if ("x".equals(name) || "ox".equals(name)) return ox;
                if ("y".equals(name) || "oy".equals(name)) return oy;
                if ("z".equals(name) || "oz".equals(name)) return oz;
                throw new IllegalArgumentException("Unknown symbol '" + name + "'");
            }
            throw new IllegalArgumentException("Expected number or '(' at position " + pos);
        }
    }
}
