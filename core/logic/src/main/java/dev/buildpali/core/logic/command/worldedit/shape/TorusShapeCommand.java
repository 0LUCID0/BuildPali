package dev.buildpali.core.logic.command.worldedit.shape;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.TorusShape;

import java.util.concurrent.CompletableFuture;

/**
 * Places a filled or hollow ring (torus) of a block with major and minor radii, at your position or given x y z.
 * Usage: /bp torus <pattern> <major> <minor> [x y z] [h|hollow]
 */
public class TorusShapeCommand implements ShapeCommand {

    @Override
    public String getId() {
        return "torus";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?torus\\s+(\\S+)\\s+([\\d.]+)\\s+([\\d.]+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(ShapeCommandContext context) {
        String blockPattern = context.getGroup(1);
        double major = Double.parseDouble(context.getGroup(2));
        double minor = Double.parseDouble(context.getGroup(3));
        boolean hollow = context.getGroup(7) != null;
        BlockPos3i position = context.extractCoordinates(new int[]{4, 5, 6});

        return executeTorus(context, blockPattern, major, minor, hollow, position);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp torus <pattern> <major> <minor> [x y z] [h|hollow]\n" +
                "Example: /bp torus stone 10 5\n" +
                "Example: /bp torus stone 10 5 h (hollow torus)\n" +
                "Example: /bp torus stone 10 5 0 0 0 (at specific coordinates)";
    }

    private CompletableFuture<CommandResult> executeTorus(
            ShapeCommandContext context,
            String blockPattern,
            double major,
            double minor,
            boolean hollow,
            BlockPos3i position) {

        WorldEditCommandsHelper.SelectionParseResult parse = WorldEditCommandsHelper.parseSelectionPattern(blockPattern, context.getBlockProvider());
        if (!parse.ok()) return parse.error();

        Shape torus = new TorusShape(major, minor, hollow, position);

        return WorldEditCommandsHelper.applyShape(context, torus, parse.pattern(), count ->
            String.format("%s torus created with radii %.1f/%.1f (%d blocks)",
                hollow ? "Hollow" : "Solid", major, minor, count)
        );
    }
}
