package dev.buildpali.core.logic.command.worldedit.shape;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.SphereShape;

import java.util.concurrent.CompletableFuture;

/**
 * Places a filled or hollow sphere of a block with a radius, at your position or given x y z.
 * Usage: /bp sphere <pattern> <radius> [x y z] [h|hollow]
 */
public class SphereShapeCommand implements ShapeCommand {

    @Override
    public String getId() {
        return "sphere";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?sphere\\s+(\\S+)\\s+([\\d.]+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(ShapeCommandContext context) {
        String blockPattern = context.getGroup(1);
        double radius = Double.parseDouble(context.getGroup(2));
        boolean hollow = context.getGroup(6) != null;
        BlockPos3i position = context.extractCoordinates(new int[]{3, 4, 5});

        return executeSphere(context, blockPattern, radius, hollow, position);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp sphere <pattern> <radius> [x y z] [h|hollow]\n" +
                "Example: /bp sphere stone 10\n" +
                "Example: /bp sphere stone 10 h (hollow sphere)\n" +
                "Example: /bp sphere stone 10 0 0 0 (at specific coordinates)";
    }

    private CompletableFuture<CommandResult> executeSphere(
            ShapeCommandContext context,
            String blockPattern,
            double radius,
            boolean hollow,
            BlockPos3i position) {

        WorldEditCommandsHelper.SelectionParseResult parse = WorldEditCommandsHelper.parseSelectionPattern(blockPattern, context.getBlockProvider());
        if (!parse.ok()) return parse.error();

        Shape sphere = new SphereShape(radius, hollow, position);

        return WorldEditCommandsHelper.applyShape(context, sphere, parse.pattern(), count ->
            String.format("%s sphere created with radius %.1f (%d blocks)",
                hollow ? "Hollow" : "Solid", radius, count)
        );
    }
}
