package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;
import dev.buildpali.api.math.MathUtil;


import java.util.concurrent.CompletableFuture;

/**
 * Raises and lowers the terrain surface in the selection by a named noise type, for random hills and dips.
 * Usage: noise <type> [scale]
 */
public class NoiseSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "noise";
    }

    @Override
    public String getPatternString() {
        return "^noise\\s+(\\w+)(?:\\s+([0-9.]+))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        String type = context.getGroup(1);
        double scale = context.getGroup(2) != null ? Double.parseDouble(context.getGroup(2)) : 1.0;

        SelectionBounds bounds = context.getBounds();
        long seed = System.currentTimeMillis();
        int modified = 0;

        int amplitude = Math.max(1, (bounds.maxY() - bounds.minY()) / 4);

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                double nx = x * scale * 0.1;
                double nz = z * scale * 0.1;
                double raw = WorldEditCommandsHelper.sampleNoise(type, nx, nz, seed);
                int delta = (int)(raw * amplitude);
                int currentTop = WorldEditCommandsHelper.findTopSolidY(context.getWorldAccess(), x, z, bounds.minY(), bounds.maxY());
                if (currentTop < bounds.minY()) continue;

                Block topBlock = context.getWorldAccess().getBlock(BlockPos3i.of(x, currentTop, z));
                if (topBlock == null) continue;

                int newTop = MathUtil.clamp(currentTop + delta, bounds.minY(), bounds.maxY());
                if (newTop == currentTop) continue;

                Block air = context.getBlockProvider().getBlock("minecraft:air");
                if (newTop < currentTop) {
                    for (int y = newTop + 1; y <= currentTop; y++) {
                        if (air != null) {
                            WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                                context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(x, y, z), air);
                        }
                    }
                } else {
                    for (int y = currentTop + 1; y <= newTop; y++) {
                        WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                            context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(x, y, z), topBlock);
                    }
                }
                modified++;
            }
        }

        final int count = modified;
        final String typeFinal = type;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Noise '%s' applied to %d columns", typeFinal, count))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: noise <type> [scale]\nExample: noise perlin 1.5";
    }
}
