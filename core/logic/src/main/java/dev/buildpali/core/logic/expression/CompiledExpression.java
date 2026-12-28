package dev.buildpali.core.logic.expression;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;

/**
 * A formula read once by {@link ExpressionParser} and evaluated per cell; it never changes, so threads can share one.
 *
 * <p>The steps are in the order the text is read, each taking its operands from a stack: evaluation is one loop, so a
 * formula of thousands of terms needs no deep recursion. The stack belongs to the call, not to this object.</p>
 */
public final class CompiledExpression {

    /**
     * The world an expression's {@code is()} reads. Masks hand one over (see the mask package's
     * {@code MaskExpressionWorld}), so the mask text inside {@code is()} means what it means anywhere else.
     */
    public interface World {
        /** True when the block at world position (x, y, z) matches {@code mask} (mask syntax). */
        boolean matches(String mask, int x, int y, int z);
    }

    /** One step; {@code stack} is how many values it adds to the stack (negative: takes away). */
    enum Op {
        NUMBER(1), X(1), Y(1), Z(1),
        ADD(-1), SUBTRACT(-1), MULTIPLY(-1), DIVIDE(-1), REMAINDER(-1), POWER(-1),
        LT(-1), LE(-1), GT(-1), GE(-1), EQ(-1), NE(-1), AND(-1), OR(-1),
        NEGATE(0), NOT(0), CALL1(0), CALL2(-1), CALL3(-2), IS(-2);

        final int stack;

        Op(int stack) {
            this.stack = stack;
        }
    }

    private final Op[] ops;
    /** The number of a NUMBER step, else unused. */
    private final double[] numbers;
    /** The function of a CALL step or the mask text of an IS step, else null. */
    private final Object[] operands;
    private final int stackSize;
    private final List<String> worldMasks;

    private CompiledExpression(Builder b) {
        int n = b.ops.size();
        this.ops = b.ops.toArray(new Op[0]);
        this.operands = b.operands.toArray();
        this.numbers = new double[n];
        for (int i = 0; i < n; i++) numbers[i] = b.numbers.get(i);
        this.stackSize = b.highest;
        this.worldMasks = Collections.unmodifiableList(new ArrayList<>(b.worldMasks));
    }

    /**
     * The mask texts the formula's {@code is()} calls read, in order (empty when it reads no world). Callers parse each
     * with the mask parser, so a bad mask is refused before any block is decided.
     */
    public List<String> worldMasks() {
        return worldMasks;
    }

    /** The result at (x, y, z), which is also the block being decided; true is 1 and false is 0. */
    public double evaluate(double x, double y, double z) {
        return evaluateAt(x, y, z, (int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z), null);
    }

    /**
     * Evaluate with x, y, z as given (an offset, or coordinates centred on a selection) while the block being decided
     * sits at world position (bx, by, bz), which {@code is()} offsets count from.
     *
     * @param world what {@code is()} reads through; null refuses {@code is()}
     */
    public double evaluateAt(double x, double y, double z, int bx, int by, int bz, World world) {
        double[] s = new double[stackSize];
        int top = -1;
        for (int i = 0; i < ops.length; i++) {
            switch (ops[i]) {
                case NUMBER: s[++top] = numbers[i]; break;
                case X: s[++top] = x; break;
                case Y: s[++top] = y; break;
                case Z: s[++top] = z; break;
                case ADD: top--; s[top] += s[top + 1]; break;
                case SUBTRACT: top--; s[top] -= s[top + 1]; break;
                case MULTIPLY: top--; s[top] *= s[top + 1]; break;
                case DIVIDE: top--; s[top] /= s[top + 1]; break;
                case REMAINDER: top--; s[top] %= s[top + 1]; break;
                case POWER: top--; s[top] = Math.pow(s[top], s[top + 1]); break;
                case LT: top--; s[top] = s[top] < s[top + 1] ? 1.0 : 0.0; break;
                case LE: top--; s[top] = s[top] <= s[top + 1] ? 1.0 : 0.0; break;
                case GT: top--; s[top] = s[top] > s[top + 1] ? 1.0 : 0.0; break;
                case GE: top--; s[top] = s[top] >= s[top + 1] ? 1.0 : 0.0; break;
                case EQ: top--; s[top] = s[top] == s[top + 1] ? 1.0 : 0.0; break;
                case NE: top--; s[top] = s[top] != s[top + 1] ? 1.0 : 0.0; break;
                case AND: top--; s[top] = s[top] != 0 && s[top + 1] != 0 ? 1.0 : 0.0; break;
                case OR: top--; s[top] = s[top] != 0 || s[top + 1] != 0 ? 1.0 : 0.0; break;
                case NEGATE: s[top] = -s[top]; break;
                case NOT: s[top] = s[top] == 0 ? 1.0 : 0.0; break;
                case CALL1: s[top] = ((DoubleUnaryOperator) operands[i]).applyAsDouble(s[top]); break;
                case CALL2:
                    top--;
                    s[top] = ((DoubleBinaryOperator) operands[i]).applyAsDouble(s[top], s[top + 1]);
                    break;
                case CALL3:
                    top -= 2;
                    s[top] = ((ExpressionParser.PointFunction) operands[i]).apply(s[top], s[top + 1], s[top + 2]);
                    break;
                case IS:
                    if (world == null) throw ExpressionParser.needsWorld();
                    top -= 2;
                    s[top] = world.matches((String) operands[i], bx + (int) Math.round(s[top]),
                        by + (int) Math.round(s[top + 1]), bz + (int) Math.round(s[top + 2])) ? 1.0 : 0.0;
                    break;
                default: throw new IllegalStateException(ops[i].name());
            }
        }
        return s[0];
    }

    /** Collects the steps while the parser reads, and how high the stack gets. */
    static final class Builder {
        private final List<Op> ops = new ArrayList<>();
        private final List<Double> numbers = new ArrayList<>();
        private final List<Object> operands = new ArrayList<>();
        private final List<String> worldMasks = new ArrayList<>();
        private int height;
        private int highest;

        private void step(Op op, double number, Object operand) {
            ops.add(op);
            numbers.add(number);
            operands.add(operand);
            height += op.stack;
            highest = Math.max(highest, height);
        }

        void add(Op op) {
            step(op, 0, null);
        }

        void number(double value) {
            step(Op.NUMBER, value, null);
        }

        void call(Op op, Object function) {
            step(op, 0, function);
        }

        void is(String mask) {
            worldMasks.add(mask);
            step(Op.IS, 0, mask);
        }

        CompiledExpression build() {
            return new CompiledExpression(this);
        }
    }
}
