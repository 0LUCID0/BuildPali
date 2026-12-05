package dev.buildpali.core.logic.expression;

import dev.buildpali.api.msg.InputException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * WorldEdit's deform expressions: statements separated by {@code ;} that move a point —
 * {@code x*=1.5; y-=0.2*sin(x*3)} — each an assignment to x, y or z ({@code =}, {@code +=},
 * {@code -=}, {@code *=}, {@code /=}) whose right side is an {@link ExpressionParser}
 * expression of the current x, y and z. Deform then fills each block with the block at the
 * point its coordinates were moved to.
 */
public final class DeformExpression {

    /** "x += expr": a variable, an assignment operator (not ==, <=, >=, !=), the expression. */
    private static final Pattern ASSIGN = Pattern.compile("^\\s*([xyz])\\s*([-+*/]?)=(?!=)\\s*(.+?)\\s*$");

    private static final class Step {
        final int axis;
        final char op;
        final ExpressionParser rhs;

        Step(int axis, char op, ExpressionParser rhs) {
            this.axis = axis;
            this.op = op;
            this.rhs = rhs;
        }
    }

    private final List<Step> steps;
    private final String source;

    private DeformExpression(List<Step> steps, String source) {
        this.steps = steps;
        this.source = source;
    }

    /** Whether {@code src} is a deform (it assigns to x, y or z) rather than a true/false expression. */
    public static boolean isDeform(String src) {
        if (src == null) return false;
        for (String part : src.split(";")) {
            if (ASSIGN.matcher(part).matches()) return true;
        }
        return false;
    }

    /** @throws IllegalArgumentException naming the statement that isn't an assignment or doesn't parse */
    public static DeformExpression parse(String src) {
        List<Step> steps = new ArrayList<Step>();
        for (String part : src.split(";")) {
            if (part.trim().isEmpty()) continue;
            Matcher m = ASSIGN.matcher(part);
            if (!m.matches()) throw new InputException("msg.parse.expr.not_assignment_x_y_z", "not an assignment to x, y or z: " + part.trim(), "part", part.trim());
            RuntimeException error = ExpressionParser.validateError(m.group(3));
            if (error != null) throw new InputException("msg.parse.expr.bad_step", m.group(3) + ": " + error.getMessage(),
                "expression", m.group(3), "error", error).withCause(error);
            if (!ExpressionParser.worldMasks(m.group(3)).isEmpty()) {
                throw new InputException("msg.parse.expr.needs_world",
                    "is() reads the world, so it works only in masks (=...), the script brush and //generate", "name", "is");
            }
            char op = m.group(2).isEmpty() ? '=' : m.group(2).charAt(0);
            steps.add(new Step("xyz".indexOf(m.group(1)), op, new ExpressionParser(m.group(3))));
        }
        if (steps.isEmpty()) throw new InputException("msg.parse.expr.no_assignments", "no assignments");
        return new DeformExpression(Collections.unmodifiableList(steps), src.trim());
    }

    /** Runs the statements on {@code xyz} in place, in order. */
    public void apply(double[] xyz) {
        for (Step s : steps) {
            double v = s.rhs.evaluate(xyz[0], xyz[1], xyz[2]);
            double cur = xyz[s.axis];
            switch (s.op) {
                case '+': xyz[s.axis] = cur + v; break;
                case '-': xyz[s.axis] = cur - v; break;
                case '*': xyz[s.axis] = cur * v; break;
                case '/': xyz[s.axis] = v == 0 ? cur : cur / v; break;
                default: xyz[s.axis] = v;
            }
        }
    }

    @Override
    public String toString() {
        return source;
    }
}
