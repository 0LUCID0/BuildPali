package dev.buildpali.core.logic.command.worldedit.shape;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.CuboidShape;

import java.util.concurrent.CompletableFuture;

/**
 * Places a filled or hollow box of a block with given width, height and depth, at your position or given x y z.
 * Usage: /bp cuboid <pattern> <width> <height> <depth> [x y z] [h|hollow]
 */
public class CuboidShapeCommand implements ShapeCommand {

    @Override
    public String getId() {
        return "cuboid";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?cuboid\\s+(\\S+)\\s+(\\d+)\\s+(\\d+)\\s+(\\d+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(ShapeCommandContext context) {
        String blockPattern = context.getGroup(1);
        int width = Integer.parseInt(context.getGroup(2));
        int height = Integer.parseInt(context.getGroup(3));
        int depth = Integer.parseInt(context.getGroup(4));
        boolean hollow = context.getGroup(8) != null;
        BlockPos3i position = context.extractCoordinates(new int[]{5, 6, 7});

        return executeCuboid(context, blockPattern, width, height, depth, hollow, position);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp cuboid <pattern> <width> <height> <depth> [x y z] [h|hollow]\n" +
                "Example: /bp cuboid stone 10 10 10\n" +
                "Example: /bp cuboid stone 10 10 10 h (hollow cuboid)\n" +
                "Example: /bp cuboid stone 10 10 10 0 0 0 (at specific coordinates)";
    }

    private CompletableFuture<CommandResult> executeCuboid(
            ShapeCommandContext context,
            String blockPattern,
            int width,
            int height,
            int depth,
            boolean hollow,
            BlockPos3i position) {

        WorldEditCommandsHelper.SelectionParseResult parse = WorldEditCommandsHelper.parseSelectionPattern(blockPattern, context.getBlockProvider());
        if (!parse.ok()) return parse.error();

        Shape cuboid = new CuboidShape(width, height, depth, hollow, position);

        return WorldEditCommandsHelper.applyShape(context, cuboid, parse.pattern(), count ->
            String.format("%s cuboid created with dimensions %d x %d x %d (%d blocks)",
                hollow ? "Hollow" : "Solid", width, height, depth, count)
        );
    }
}
