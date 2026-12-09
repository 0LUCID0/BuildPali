package dev.buildpali.core.logic.command.worldedit.shape;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.CircleShape;

import java.util.concurrent.CompletableFuture;
import java.util.Locale;

/**
 * Places a flat filled or hollow disc of a block at a radius, facing a chosen axis, at your position or given x y z.
 * Usage: /bp circle <pattern> <radius> [axis] [x y z] [h|hollow]
 * Axis: x, y (default), z
 */
public class CircleShapeCommand implements ShapeCommand {

    @Override
    public String getId() {
        return "circle";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?circle\\s+(\\S+)\\s+([\\d.]+)(?:\\s+(x|y|z))?(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(ShapeCommandContext context) {
        String blockPattern = context.getGroup(1);
        double radius = Double.parseDouble(context.getGroup(2));
        String axis = context.getGroup(3) != null ? context.getGroup(3) : "y";
        boolean hollow = context.getGroup(7) != null;
        BlockPos3i position = context.extractCoordinates(new int[]{4, 5, 6});

        return executeCircle(context, blockPattern, radius, axis, hollow, position);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp circle <pattern> <radius> [axis] [x y z] [h|hollow]\n" +
                "Axis: x, y (default), z\n" +
                "Example: /bp circle stone 10\n" +
                "Example: /bp circle stone 10 y h (hollow circle on Y axis)\n" +
                "Example: /bp circle stone 10 x (circle on X axis)\n" +
                "Example: /bp circle stone 10 z 0 0 0 (at specific coordinates)";
    }

    private CompletableFuture<CommandResult> executeCircle(
            ShapeCommandContext context,
            String blockPattern,
            double radius,
            String axis,
            boolean hollow,
            BlockPos3i position) {

        WorldEditCommandsHelper.SelectionParseResult parse = WorldEditCommandsHelper.parseSelectionPattern(blockPattern, context.getBlockProvider());
        if (!parse.ok()) return parse.error();

        Shape circle = new CircleShape(radius, axis, hollow, position);

        return WorldEditCommandsHelper.applyShape(context, circle, parse.pattern(), count ->
            String.format("%s circle created with radius %.1f on %s axis (%d blocks)",
                hollow ? "Hollow" : "Solid", radius, axis.toUpperCase(Locale.ROOT), count)
        );
    }
}
