package dev.buildpali.core.logic.brush;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.expression.CompiledExpression;
import dev.buildpali.core.logic.expression.ExpressionParser;
import dev.buildpali.core.logic.expression.ExpressionBudget;
import dev.buildpali.core.logic.edit.mask.WorldAwareMask;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import dev.buildpali.core.logic.edit.mask.MaskExpressionWorld;

/**
 * Script brush (Axiom's): places the pattern wherever an expression of x, y, z — the offset
 * from the clicked block — is true, inside a cube of the brush radius. "y &lt; sin(x/3)*2"
 * paints a wave, "x**2+z**2 &lt; 9 &amp;&amp; y == 0" a disc, "rand(1) &lt; 0.2" a sprinkle, and
 * "is('air',0,1,0) &amp;&amp; is('grass_block')" the grass blocks open to the sky.
 */
public class ScriptBrush extends AbstractBrush implements BrushTool {

    private final Pattern pattern;
    private final String expression;
    /** Null when the expression cannot be read or holds a bad mask: the brush then does nothing. */
    private final CompiledExpression formula;

    public ScriptBrush(int radius, Pattern pattern, String expression) {
        this.size = Math.max(1, radius);
        this.pattern = pattern;
        this.expression = expression;
        this.formula = checkError(expression) == null ? ExpressionParser.compile(expression) : null;
    }

    /** Null when {@code expression} evaluates, else why not. */
    public static String check(String expression) {
        RuntimeException e = checkError(expression);
        return e == null ? null : e.getMessage();
    }

    /** {@link #check} as the exception, which the player's language can show. */
    public static RuntimeException checkError(String expression) {
        if (expression == null || expression.trim().isEmpty()) return new InputException("msg.parse.expr.empty", "empty expression");
        try {
            MaskExpressionWorld.checkMasks(ExpressionParser.compile(expression));   // a bad mask inside is() is refused here, not mid-stroke
            return null;
        } catch (RuntimeException e) {
            return e;
        }
    }

    /** What is() reads: the brush's own view of the world, with the clicked block as the edit's origin. */
    private static WorldAwareMask.WorldAccessor accessor(final BrushContext context, final BlockPos3i center) {
        return new WorldAwareMask.WorldAccessor() {
            @Override
            public String getBlockAt(BlockPos3i pos) {
                Block b = context.getBlock(pos);
                return b == null ? "minecraft:air" : b.getId();
            }

            @Override
            public Map<String, String> getStateAt(BlockPos3i pos) {
                Block b = context.getBlock(pos);
                return b == null ? null : b.getProperties();
            }

            @Override
            public BlockPos3i origin() {
                return center;
            }

            @Override
            public String playerId() {
                return context.getPlayerId();
            }
        };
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
        if (pattern == null || formula == null) return;
        BlockPos3i center = context.getTargetPos();
        CompiledExpression.World world = new MaskExpressionWorld(accessor(context, center));
        // decide every block first, then write: is() reads the world as it was before this stroke,
        // not the blocks the stroke has just placed (which would make the result depend on loop order)
        List<BlockPos3i> picked = new ArrayList<>();
        for (int x = -size; x <= size; x++) {
            ExpressionBudget.check();   // the player's //timeout
            for (int y = -size; y <= size; y++) {
                for (int z = -size; z <= size; z++) {
                    boolean on;
                    try {
                        on = formula.evaluateAt(x, y, z,
                            center.getX() + x, center.getY() + y, center.getZ() + z, world) > 0;
                    } catch (RuntimeException e) {
                        return;   // a mask inside is() fails the same way everywhere: stop, don't spam
                    }
                    if (!on) continue;
                    BlockPos3i pos = BlockPos3i.of(center.getX() + x, center.getY() + y, center.getZ() + z);
                    if (context.isWithinBounds(pos)) picked.add(pos);
                }
            }
        }
        for (BlockPos3i pos : picked) {
            Block chosen = pattern.apply(null, pos, context.getBlock(pos));
            if (chosen != null) context.setBlock(pos, chosen);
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
