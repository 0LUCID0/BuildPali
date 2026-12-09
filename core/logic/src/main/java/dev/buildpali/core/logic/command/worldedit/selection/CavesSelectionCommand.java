package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Carves noise-shaped caves out of the solid blocks in the selection, where a higher density hollows out more.
 * Usage: caves [density] [seed]
 */
public class CavesSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "caves";
    }

    @Override
    public String getPatternString() {
        return "^caves(?:\\s+([0-9.]+))?(?:\\s+(-?\\d+))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        double density = context.getGroup(1) != null ? Double.parseDouble(context.getGroup(1)) : 0.5;
        long seed = context.getGroup(2) != null ? Long.parseLong(context.getGroup(2))
            : ThreadLocalRandom.current().nextLong(1L << 48);

        Block air = context.getBlockProvider().getBlock("minecraft:air");
        if (air == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.block_missing", "block", "air"));
        }

        SelectionBounds bounds = context.getBounds();
        int carved = 0;

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    if (carves(x, y, z, seed, density)) {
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
        final long seedFinal = seed;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format(Locale.ROOT,
                "Caves carved: %d blocks removed (density=%.2f, seed=%d)", count, densityFinal, seedFinal))
        );
    }

    /**
     * Whether the cave noise hollows out this cell: two noise fields near zero at once, in a band that widens with
     * {@code density}, so a higher density carves more (0.5 carves what the old default did).
     */
    static boolean carves(int x, int y, int z, long seed, double density) {
        double freq = 0.08;
        double n1 = WorldEditCommandsHelper.sampleNoise3D(x * freq, y * freq * 1.5, z * freq, seed);
        double n2 = WorldEditCommandsHelper.sampleNoise3D(x * freq + 100, y * freq * 1.5 + 50, z * freq + 200, seed + 1);
        return Math.abs(n1) + Math.abs(n2) < density * 0.8;
    }

    @Override
    public String getUsageMessage() {
        return "Usage: caves [density] [seed]\nExample: caves 0.4 1234";
    }
}
