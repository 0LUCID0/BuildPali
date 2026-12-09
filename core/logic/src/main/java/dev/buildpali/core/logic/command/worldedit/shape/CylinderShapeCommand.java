package dev.buildpali.core.logic.command.worldedit.shape;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.CylinderShape;

import java.util.concurrent.CompletableFuture;

/**
 * Places a filled or hollow upright cylinder of a block with a radius and height, at your position or given x y z.
 * Usage: /bp cylinder <pattern> <radius> <height> [x y z] [h|hollow]
 */
public class CylinderShapeCommand implements ShapeCommand {

    @Override
    public String getId() {
        return "cylinder";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?cyl(?:inder)?\\s+(\\S+)\\s+([\\d.]+)\\s+(\\d+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(ShapeCommandContext context) {
        String blockPattern = context.getGroup(1);
        double radius = Double.parseDouble(context.getGroup(2));
        int height = Integer.parseInt(context.getGroup(3));
        boolean hollow = context.getGroup(7) != null;
        BlockPos3i position = context.extractCoordinates(new int[]{4, 5, 6});

        return executeCylinder(context, blockPattern, radius, height, hollow, position);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp cylinder <pattern> <radius> <height> [x y z] [h|hollow]\n" +
                "Usage: /bp cyl <pattern> <radius> <height> [x y z] [h|hollow] (shorthand)\n" +
                "Example: /bp cylinder stone 5 10\n" +
                "Example: /bp cylinder stone 5 10 h (hollow cylinder)\n" +
                "Example: /bp cylinder stone 5 10 0 0 0 (at specific coordinates)";
    }

    private CompletableFuture<CommandResult> executeCylinder(
            ShapeCommandContext context,
            String blockPattern,
            double radius,
            int height,
            boolean hollow,
            BlockPos3i position) {

        WorldEditCommandsHelper.SelectionParseResult parse = WorldEditCommandsHelper.parseSelectionPattern(blockPattern, context.getBlockProvider());
        if (!parse.ok()) return parse.error();

        Shape cylinder = new CylinderShape(radius, height, hollow, position);

        return WorldEditCommandsHelper.applyShape(context, cylinder, parse.pattern(), count ->
            String.format("%s cylinder created with radius %.1f and height %d (%d blocks)",
                hollow ? "Hollow" : "Solid", radius, height, count)
        );
    }
}
