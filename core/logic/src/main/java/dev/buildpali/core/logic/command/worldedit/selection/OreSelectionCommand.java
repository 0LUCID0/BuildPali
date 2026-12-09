package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;
import dev.buildpali.core.logic.edit.pattern.PatternParser;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Scatters round veins of a pattern through the solid blocks of the selection to place ore deposits.
 * Usage: ore <pattern> <size> [count]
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

        String patternText = context.getGroup(1);
        int size = Integer.parseInt(context.getGroup(2));
        int count = context.getGroup(3) != null ? Integer.parseInt(context.getGroup(3)) : 1;

        Pattern pattern;
        try {
            pattern = PatternParser.parse(patternText, context.getBlockProvider()::getBlock);
        } catch (Exception e) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.bad_pattern", "detail", e));
        }

        SelectionBounds bounds = context.getBounds();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int sizeX = bounds.maxX() - bounds.minX(), sizeY = bounds.maxY() - bounds.minY(), sizeZ = bounds.maxZ() - bounds.minZ();
        if (sizeX < 1 || sizeY < 1 || sizeZ < 1) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.ore_too_small"));
        }

        Mask active = context.getActiveMask();
        Mask global = context.getGlobalMask();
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
                        int x = ox + dx, y = oy + dy, z = oz + dz;
                        if (x < bounds.minX() || x > bounds.maxX() || y < bounds.minY() || y > bounds.maxY()
                            || z < bounds.minZ() || z > bounds.maxZ()) continue;
                        BlockPos3i pos = BlockPos3i.of(x, y, z);
                        Block cur = context.getWorldAccess().getBlock(pos);
                        if (cur == null || WorldEditCommandsHelper.isAir(cur)) continue;
                        if (active != null && !active.test(pos, cur.getId())) continue;
                        if (global != null && !global.test(pos, cur.getId())) continue;
                        context.getSession().setBlockWithPattern(pos, pattern);
                        placed++;
                    }
                }
            }
        }

        final int total = placed;
        final int finalCount = count;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Ore '%s': placed %d blocks in %d veins", patternText, total, finalCount))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: ore <pattern> <size> [count]\nExample: ore coal_ore 4 8";
    }
}
