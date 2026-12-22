package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.concurrent.CompletableFuture;

/**
 * Repeats the selection's blocks end to end a number of times in a direction, optionally moving the selection.
 * Usage: stack <count> [direction] [-s]
 */
public class StackSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "stack";
    }

    @Override
    public String getPatternString() {
        return "^stack\\s+(\\d+)(?:\\s+(\\w+))?(?:\\s+(-s))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        int count = Integer.parseInt(context.getGroup(1));
        String direction = context.getGroup(2) != null ? context.getGroup(2) : "me";
        boolean moveSelection = context.getGroup(3) != null;

        int[] dv = directionVector(direction);
        if (dv == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.unknown_direction", "direction", direction));
        }

        SelectionBounds bounds = context.getBounds();
        int sizeX = bounds.maxX() - bounds.minX() + 1;
        int sizeY = bounds.maxY() - bounds.minY() + 1;
        int sizeZ = bounds.maxZ() - bounds.minZ() + 1;

        int stepX = dv[0] != 0 ? sizeX * dv[0] : 0;
        int stepY = dv[1] != 0 ? sizeY * dv[1] : 0;
        int stepZ = dv[2] != 0 ? sizeZ * dv[2] : 0;

        // Prefetch the source region so reading doesn't wait per chunk on the server thread.
        context.getWorldAccess().prefetch(bounds.minX(), bounds.minY(), bounds.minZ(),
            bounds.maxX(), bounds.maxY(), bounds.maxZ());

        // Snapshot: the selection's own cells (a sphere, cylinder or polygon: its shape, not its box - the corners
        // round a sphere were stacked too, over whatever stood beside each copy); a cell left null is not placed
        java.util.function.Predicate<BlockPos3i> shape = context.getRegion();
        Block[][][] snap = new Block[sizeX][sizeY][sizeZ];
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    BlockPos3i at = BlockPos3i.of(x, y, z);
                    if (shape != null && !shape.test(at)) continue;
                    snap[x - bounds.minX()][y - bounds.minY()][z - bounds.minZ()] = context.getWorldAccess().getBlock(at);
                }
            }
        }

        // Write each copy in target section order so whole 16x16x16 sections reach the bulk section writer.
        final int[] placed = {0};
        final int minX = bounds.minX(), minY = bounds.minY(), minZ = bounds.minZ();
        for (int i = 1; i <= count; i++) {
            final int ox = stepX * i, oy = stepY * i, oz = stepZ * i;
            PackedPos.forEachBySection(minX + ox, minY + oy, minZ + oz,
                bounds.maxX() + ox, bounds.maxY() + oy, bounds.maxZ() + oz,
                (x, y, z) -> {
                    Block b = snap[x - ox - minX][y - oy - minY][z - oz - minZ];
                    if (b != null) {
                        context.getSession().setBlock(BlockPos3i.of(x, y, z), b);
                        placed[0]++;
                    }
                });
        }

        final int total = placed[0];
        final int lastOX = stepX * count, lastOY = stepY * count, lastOZ = stepZ * count;
        final int[] np1 = moveSelection ? new int[]{context.getSelectionPos1().getX() + lastOX, context.getSelectionPos1().getY() + lastOY, context.getSelectionPos1().getZ() + lastOZ} : null;
        final int[] np2 = moveSelection ? new int[]{context.getSelectionPos2().getX() + lastOX, context.getSelectionPos2().getY() + lastOY, context.getSelectionPos2().getZ() + lastOZ} : null;

        return context.getSession().commit().thenApply(result -> new CommandResult(
            true,
            String.format("Stacked x%d (%d blocks total)", count, total),
            np1, np2
        ));
    }

    private static int[] directionVector(String dir) {
        dev.buildpali.core.logic.type.Direction d = dev.buildpali.core.logic.type.Direction.block(dir == null ? "south" : dir);
        return d == null ? null : d.times(1);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: stack <count> [direction] [-s]\nExample: stack 5 east -s";
    }
}
