package dev.buildpali.core.logic.command.worldedit.shape;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.BlobShape;

import java.util.concurrent.CompletableFuture;

/**
 * FastAsyncWorldEdit's //blob: a distorted sphere.
 * Usage: /bp blob &lt;pattern&gt; &lt;radius&gt; [frequency] [amplitude] [x y z]
 * (frequency 1 and amplitude 0.5 by default).
 */
public class BlobShapeCommand implements ShapeCommand {

    @Override
    public String getId() {
        return "blob";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?blob\\s+(\\S+)\\s+([\\d.]+)(?:\\s+([\\d.]+)\\s+([\\d.]+))?(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(ShapeCommandContext context) {
        String blockPattern = context.getGroup(1);
        double radius = Double.parseDouble(context.getGroup(2));
        double frequency = context.getGroup(3) != null ? Double.parseDouble(context.getGroup(3)) : 1.0;
        double amplitude = context.getGroup(4) != null ? Double.parseDouble(context.getGroup(4)) : 0.5;
        BlockPos3i position = context.extractCoordinates(new int[]{5, 6, 7});
        WorldEditCommandsHelper.SelectionParseResult parse = WorldEditCommandsHelper.parseSelectionPattern(blockPattern, context.getBlockProvider());
        if (!parse.ok()) return parse.error();
        if (radius <= 0 || radius > 64) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.blob_radius"));
        }
        BlobShape blob = new BlobShape(radius, frequency, amplitude, position, System.nanoTime());
        return WorldEditCommandsHelper.applyShape(context, blob, parse.pattern(), count ->
            String.format("Blob created with radius %.1f (%d blocks)", radius, count));
    }

    @Override
    public String getUsageMessage() {
        return "Usage: blob <pattern> <radius> [frequency amplitude] [x y z]   e.g. blob stone 6 1.0 0.5";
    }
}
