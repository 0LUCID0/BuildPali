package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;
import java.util.concurrent.ThreadLocalRandom;


import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Scatters round veins of a block through the solid blocks of the selection to place ore deposits.
 * Usage: ore <block> <size> [count]
 */
public class OreSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "ore";
    }

    @Override
    public String getPatternString() {
        return "^ore\\s+(\\S+)\\s+(\\d+)(?:\\s+(\\d+))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        String blockId = context.getGroup(1);
        int size = Integer.parseInt(context.getGroup(2));
        int count = context.getGroup(3) != null ? Integer.parseInt(context.getGroup(3)) : 1;

        Block ore = context.getBlockProvider().getBlock("minecraft:" + blockId);
        if (ore == null) ore = context.getBlockProvider().getBlock(blockId);
        if (ore == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.unknown_block", "block", blockId));
        }

        final Block oreBlock = ore;
        SelectionBounds bounds = context.getBounds();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int sizeX = bounds.maxX() - bounds.minX(), sizeY = bounds.maxY() - bounds.minY(), sizeZ = bounds.maxZ() - bounds.minZ();
        if (sizeX < 1 || sizeY < 1 || sizeZ < 1) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.ore_too_small"));
        }

        int placed = 0;
        for (int v = 0; v < count; v++) {
            int ox = bounds.minX() + rng.nextInt(sizeX + 1);
            int oy = bounds.minY() + rng.nextInt(sizeY + 1);
            int oz = bounds.minZ() + rng.nextInt(sizeZ + 1);
            int r = Math.max(1, size / 2);
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (dx*dx + dy*dy + dz*dz > r*r) continue;
                        if (rng.nextDouble() > 0.7) continue;
                        BlockPos3i pos = BlockPos3i.of(ox+dx, oy+dy, oz+dz);
                        if (ox+dx >= bounds.minX() && ox+dx <= bounds.maxX() &&
                            oy+dy >= bounds.minY() && oy+dy <= bounds.maxY() &&
                            oz+dz >= bounds.minZ() && oz+dz <= bounds.maxZ()) {
                            Block cur = context.getWorldAccess().getBlock(pos);
                            if (cur != null && !WorldEditCommandsHelper.isAir(cur)) {
                                WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                                    context.getActiveMask(), context.getGlobalMask(), pos, oreBlock);
                                placed++;
                            }
                        }
                    }
                }
            }
        }

        final int total = placed;
        final int finalCount = count;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Ore '%s': placed %d blocks in %d veins", blockId, total, finalCount))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: ore <block> <size> [count]\nExample: ore coal_ore 4 8";
    }
}
