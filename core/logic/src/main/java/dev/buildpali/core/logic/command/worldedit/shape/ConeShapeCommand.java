package dev.buildpali.core.logic.command.worldedit.shape;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.ConeShape;

import java.util.concurrent.CompletableFuture;

/**
 * Places a filled or hollow cone of a block with a base radius and height, at your position or given x y z.
 * Usage: /bp cone <pattern> <radius> <height> [x y z] [h|hollow]
 */
public class ConeShapeCommand implements ShapeCommand {

    @Override
    public String getId() {
        return "cone";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?cone\\s+(\\S+)\\s+([\\d.]+)\\s+(\\d+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(ShapeCommandContext context) {
        String blockPattern = context.getGroup(1);
        double radius = Double.parseDouble(context.getGroup(2));
        int height = Integer.parseInt(context.getGroup(3));
        boolean hollow = context.getGroup(7) != null;
        BlockPos3i position = context.extractCoordinates(new int[]{4, 5, 6});

        return executeCone(context, blockPattern, radius, height, hollow, position);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp cone <pattern> <radius> <height> [x y z] [h|hollow]\n" +
                "Example: /bp cone stone 5 10\n" +
                "Example: /bp cone stone 5 10 h (hollow cone)\n" +
                "Example: /bp cone stone 5 10 0 0 0 (at specific coordinates)";
    }

    private CompletableFuture<CommandResult> executeCone(
            ShapeCommandContext context,
            String blockPattern,
            double radius,
            int height,
            boolean hollow,
            BlockPos3i position) {

        WorldEditCommandsHelper.SelectionParseResult parse = WorldEditCommandsHelper.parseSelectionPattern(blockPattern, context.getBlockProvider());
        if (!parse.ok()) return parse.error();

        Shape cone = new ConeShape(radius, height, hollow, position);

        return WorldEditCommandsHelper.applyShape(context, cone, parse.pattern(), count ->
            String.format("%s cone created with radius %.1f, height %d (%d blocks)",
                hollow ? "Hollow" : "Solid", radius, height, count)
        );
    }
}
