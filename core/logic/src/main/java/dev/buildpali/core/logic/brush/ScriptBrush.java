package dev.buildpali.core.logic.brush;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.expression.ExpressionParser;
import dev.buildpali.core.logic.expression.ExpressionBudget;

/**
 * Script brush (Axiom's): places the pattern wherever an expression of x, y, z — the offset
 * from the clicked block — is true, inside a cube of the brush radius. "y &lt; sin(x/3)*2"
 * paints a wave, "x^2+z^2 &lt; 9 &amp;&amp; y == 0" a disc, "rand(1) &lt; 0.2" a sprinkle.
 */
public class ScriptBrush extends AbstractBrush implements BrushTool {

    private final Pattern pattern;
    private final String expression;

    public ScriptBrush(int radius, Pattern pattern, String expression) {
        this.size = Math.max(1, radius);
        this.pattern = pattern;
        this.expression = expression;
    }

    /** Null when {@code expression} evaluates, else why not. */
    public static String check(String expression) {
        RuntimeException e = checkError(expression);
        return e == null ? null : e.getMessage();
    }

    /** {@link #check} as the exception, which the player's language can show. */
    public static RuntimeException checkError(String expression) {
        if (expression == null || expression.trim().isEmpty()) return new InputException("msg.parse.expr.empty", "empty expression");
        return ExpressionParser.validateError(expression);
    }

    @Override
    public String getBrushId() {
        return "script";
    }

    @Override
    public String getDisplayName() {
        return "Script Brush";
    }

    @Override
    public void apply(BrushContext context) {
        if (pattern == null || check(expression) != null) return;
        ExpressionParser parser = new ExpressionParser(expression);
        BlockPos3i center = context.getTargetPos();
        for (int x = -size; x <= size; x++) {
            ExpressionBudget.check();   // the player's //timeout
            for (int y = -size; y <= size; y++) {
                for (int z = -size; z <= size; z++) {
                    boolean on;
                    try {
                        on = parser.evaluateBoolean(x, y, z);
                    } catch (RuntimeException e) {
                        return;   // fails the same way everywhere: stop, don't spam
                    }
                    if (!on) continue;
                    BlockPos3i pos = BlockPos3i.of(center.getX() + x, center.getY() + y, center.getZ() + z);
                    if (!context.isWithinBounds(pos)) continue;
                    Block chosen = pattern.apply(null, pos, context.getBlock(pos));
                    if (chosen != null) context.setBlock(pos, chosen);
                }
            }
        }
    }

    @Override
    public int getEstimatedBlockCount() {
        int side = 2 * size + 1;
        return side * side * side;
    }

    @Override
    public Block getMaterial() {
        return null;
    }

    @Override
    public void setMaterial(Block block) {
        // the pattern decides
    }

    @Override
    public BrushTool copy() {
        return new ScriptBrush(size, pattern, expression);
    }
}
