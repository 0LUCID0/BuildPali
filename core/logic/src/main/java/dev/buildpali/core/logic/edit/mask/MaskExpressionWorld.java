package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.expression.ExpressionParser;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Answers an expression's {@code is('mask', dx, dy, dz)} through the mask parser and a bound world, so the mask text
 * inside an expression means exactly what the same text means as a mask anywhere else.
 */
public final class MaskExpressionWorld implements ExpressionParser.World {

    private final WorldAwareMask.WorldAccessor accessor;
    /** Each mask text parsed and bound once; edits ask the same few texts millions of times. */
    private final Map<String, Mask> masks = new ConcurrentHashMap<>();

    public MaskExpressionWorld(WorldAwareMask.WorldAccessor accessor) {
        this.accessor = accessor;
    }

    @Override
    public boolean matches(String mask, int x, int y, int z) {
        Mask m = masks.get(mask);
        if (m == null) {
            m = WorldAwareMask.bindIfAware(MaskParser.parse(mask), accessor);
            masks.put(mask, m);
        }
        BlockPos3i pos = BlockPos3i.of(x, y, z);
        String id = accessor.getBlockAt(pos);
        return m.test(pos, id != null ? id : "minecraft:air");
    }

    /**
     * Parses every mask {@code expression}'s {@code is()} calls read, so a bad one is refused before any block is
     * decided. Throws the mask parser's refusal; returns true when the expression reads the world at all.
     */
    public static boolean checkMasks(String expression) {
        boolean any = false;
        for (String text : ExpressionParser.worldMasks(expression)) {
            MaskParser.parse(text);
            any = true;
        }
        return any;
    }
}
