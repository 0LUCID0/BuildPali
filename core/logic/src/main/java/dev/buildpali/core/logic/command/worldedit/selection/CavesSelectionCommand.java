package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Carves random noise-shaped caves out of the solid blocks in the selection, with an optional density.
 * Usage: caves [density]
 */
public class CavesSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "caves";
    }

    @Override
    public String getPatternString() {
        return "^caves(?:\\s+([0-9.]+))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        double density = context.getGroup(1) != null ? Double.parseDouble(context.getGroup(1)) : 0.5;

        Block air = context.getBlockProvider().getBlock("minecraft:air");
        if (air == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.block_missing", "block", "air"));
        }

        SelectionBounds bounds = context.getBounds();
        long seed = System.currentTimeMillis();
        double threshold = 1.0 - density;
        double freq = 0.08;
        int carved = 0;

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    double n1 = WorldEditCommandsHelper.sampleNoise3D(x * freq, y * freq * 1.5, z * freq, seed);
                    double n2 = WorldEditCommandsHelper.sampleNoise3D(x * freq + 100, y * freq * 1.5 + 50, z * freq + 200, seed + 1);
                    double combined = Math.abs(n1) + Math.abs(n2);
                    if (combined < threshold * 0.8) {
                        Block cur = context.getWorldAccess().getBlock(BlockPos3i.of(x, y, z));
                        if (cur != null && !WorldEditCommandsHelper.isAir(cur)) {
                            WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                                context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(x, y, z), air);
                            carved++;
                        }
                    }
                }
            }
        }

        final int count = carved;
        final double densityFinal = density;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Caves carved: %d blocks removed (density=%.1f)", count, densityFinal))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: caves [density]\nExample: caves 0.4";
    }
}
