package dev.buildpali.core.logic.command.worldedit.shape;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.PyramidShape;

import java.util.concurrent.CompletableFuture;

/**
 * Places a filled or hollow stepped pyramid of a block of a given size, at your position or given x y z.
 * Usage: /bp pyramid <pattern> <size> [x y z] [h|hollow]
 */
public class PyramidShapeCommand implements ShapeCommand {

    @Override
    public String getId() {
        return "pyramid";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?pyramid\\s+(\\S+)\\s+(\\d+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(ShapeCommandContext context) {
        String blockPattern = context.getGroup(1);
        int size = Integer.parseInt(context.getGroup(2));
        boolean hollow = context.getGroup(6) != null;
        BlockPos3i position = context.extractCoordinates(new int[]{3, 4, 5});

        return executePyramid(context, blockPattern, size, hollow, position);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp pyramid <pattern> <size> [x y z] [h|hollow]\n" +
                "Example: /bp pyramid stone 10\n" +
                "Example: /bp pyramid stone 10 h (hollow pyramid)\n" +
                "Example: /bp pyramid stone 10 0 0 0 (at specific coordinates)";
    }

    private CompletableFuture<CommandResult> executePyramid(
            ShapeCommandContext context,
            String blockPattern,
            int size,
            boolean hollow,
            BlockPos3i position) {

        WorldEditCommandsHelper.SelectionParseResult parse = WorldEditCommandsHelper.parseSelectionPattern(blockPattern, context.getBlockProvider());
        if (!parse.ok()) return parse.error();

        Shape pyramid = new PyramidShape(size, size, hollow, position);

        return WorldEditCommandsHelper.applyShape(context, pyramid, parse.pattern(), count ->
            String.format("%s pyramid created with size %d (%d blocks)",
                hollow ? "Hollow" : "Solid", size, count)
        );
    }
}
