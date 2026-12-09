package dev.buildpali.core.logic.command.worldedit.shape;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.DomeShape;

import java.util.concurrent.CompletableFuture;

/**
 * Places a filled or hollow half sphere of a block opening in a chosen direction, at your position or given x y z.
 * Usage: /bp dome <pattern> <radius> [direction] [x y z] [h|hollow]
 * Direction: up (default), down, north, south, east, west
 */
public class DomeShapeCommand implements ShapeCommand {

    @Override
    public String getId() {
        return "dome";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?dome\\s+(\\S+)\\s+([\\d.]+)(?:\\s+(up|down|north|south|east|west))?(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(ShapeCommandContext context) {
        String blockPattern = context.getGroup(1);
        double radius = Double.parseDouble(context.getGroup(2));
        String direction = context.getGroup(3) != null ? context.getGroup(3) : "up";
        boolean hollow = context.getGroup(7) != null;
        BlockPos3i position = context.extractCoordinates(new int[]{4, 5, 6});

        return executeDome(context, blockPattern, radius, direction, hollow, position);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp dome <pattern> <radius> [direction] [x y z] [h|hollow]\n" +
                "Direction: up (default), down, north, south, east, west\n" +
                "Example: /bp dome stone 10\n" +
                "Example: /bp dome stone 10 up h (hollow dome pointing up)\n" +
                "Example: /bp dome stone 10 down (dome pointing down)\n" +
                "Example: /bp dome stone 10 north 0 0 0 (at specific coordinates)";
    }

    private CompletableFuture<CommandResult> executeDome(
            ShapeCommandContext context,
            String blockPattern,
            double radius,
            String direction,
            boolean hollow,
            BlockPos3i position) {

        WorldEditCommandsHelper.SelectionParseResult parse = WorldEditCommandsHelper.parseSelectionPattern(blockPattern, context.getBlockProvider());
        if (!parse.ok()) return parse.error();

        Shape dome = new DomeShape(radius, hollow, direction, position);

        return WorldEditCommandsHelper.applyShape(context, dome, parse.pattern(), count ->
            String.format("%s dome created with radius %.1f, direction %s (%d blocks)",
                hollow ? "Hollow" : "Solid", radius, direction, count)
        );
    }
}
