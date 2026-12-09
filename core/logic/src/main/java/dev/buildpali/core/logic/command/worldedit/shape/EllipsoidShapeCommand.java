package dev.buildpali.core.logic.command.worldedit.shape;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.EllipsoidShape;

import java.util.concurrent.CompletableFuture;

/**
 * Places a filled or hollow ellipsoid of a block with separate x, y and z radii, at your position or given x y z.
 * Usage: /bp ellipsoid <pattern> <radiusX> <radiusY> <radiusZ> [x y z] [h|hollow]
 */
public class EllipsoidShapeCommand implements ShapeCommand {

    @Override
    public String getId() {
        return "ellipsoid";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?ellipsoid\\s+(\\S+)\\s+([\\d.]+)\\s+([\\d.]+)\\s+([\\d.]+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(ShapeCommandContext context) {
        String blockPattern = context.getGroup(1);
        double radiusX = Double.parseDouble(context.getGroup(2));
        double radiusY = Double.parseDouble(context.getGroup(3));
        double radiusZ = Double.parseDouble(context.getGroup(4));
        boolean hollow = context.getGroup(8) != null;
        BlockPos3i position = context.extractCoordinates(new int[]{5, 6, 7});

        return executeEllipsoid(context, blockPattern, radiusX, radiusY, radiusZ, hollow, position);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp ellipsoid <pattern> <radiusX> <radiusY> <radiusZ> [x y z] [h|hollow]\n" +
                "Example: /bp ellipsoid stone 10 5 8\n" +
                "Example: /bp ellipsoid stone 10 5 8 h (hollow ellipsoid)\n" +
                "Example: /bp ellipsoid stone 10 5 8 0 0 0 (at specific coordinates)";
    }

    private CompletableFuture<CommandResult> executeEllipsoid(
            ShapeCommandContext context,
            String blockPattern,
            double radiusX,
            double radiusY,
            double radiusZ,
            boolean hollow,
            BlockPos3i position) {

        WorldEditCommandsHelper.SelectionParseResult parse = WorldEditCommandsHelper.parseSelectionPattern(blockPattern, context.getBlockProvider());
        if (!parse.ok()) return parse.error();

        Shape ellipsoid = new EllipsoidShape(radiusX, radiusY, radiusZ, hollow, position);

        return WorldEditCommandsHelper.applyShape(context, ellipsoid, parse.pattern(), count ->
            String.format("%s ellipsoid created with radii %.1f/%.1f/%.1f (%d blocks)",
                hollow ? "Hollow" : "Solid", radiusX, radiusY, radiusZ, count)
        );
    }
}
