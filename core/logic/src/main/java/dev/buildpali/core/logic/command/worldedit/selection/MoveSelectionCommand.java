package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Moves the selected blocks a number of blocks in a direction, optionally taking the selection along.
 * Usage: move <count> [direction] [-s] [-a]  (-s: the selection follows; -a: the selection's air stays behind, as
 * WorldEdit's //move -a)
 */
public class MoveSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "move";
    }

    @Override
    public String getPatternString() {
        return "^move\\s+(\\d+)(?:\\s+(\\w+))?((?:\\s+-[sa])*)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        int count = Integer.parseInt(context.getGroup(1));
        String direction = context.getGroup(2) != null ? context.getGroup(2) : "me";
        String flags = context.getGroup(3) == null ? "" : context.getGroup(3);
        boolean moveSelection = flags.contains("-s");
        boolean skipAir = flags.contains("-a");

        int[] dv = directionVector(direction);
        if (dv == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.unknown_direction", "direction", direction));
        }

        SelectionBounds bounds = context.getBounds();
        int dx = dv[0] * count, dy = dv[1] * count, dz = dv[2] * count;
        int sizeX = bounds.maxX() - bounds.minX() + 1;
        int sizeY = bounds.maxY() - bounds.minY() + 1;
        int sizeZ = bounds.maxZ() - bounds.minZ() + 1;

        // 1. Snapshot: the selection's own cells (its shape, not its box: the corners round a sphere were moved and
        // cleared too); a cell left null neither moves nor turns to air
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

        // 2. Each cell once, decided here: the source cells air, then the moved blocks over them. Written as a clear
        // and then a place, a short move (up one, over its own cells) could come out as air where the two overlapped -
        // the session flushes by section, not in order. With -a the selection's air does not move (it would clear what
        // stands at the destination).
        Block air = context.getBlockProvider().getBlock("minecraft:air");
        Map<BlockPos3i, Block> finalState = new LinkedHashMap<BlockPos3i, Block>();
        if (air != null) {
            for (int x = bounds.minX(); x <= bounds.maxX(); x++)
                for (int y = bounds.minY(); y <= bounds.maxY(); y++)
                    for (int z = bounds.minZ(); z <= bounds.maxZ(); z++)
                        if (snap[x - bounds.minX()][y - bounds.minY()][z - bounds.minZ()] != null)
                            finalState.put(BlockPos3i.of(x, y, z), air);
        }
        int placed = 0;
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    Block b = snap[x - bounds.minX()][y - bounds.minY()][z - bounds.minZ()];
                    if (b == null || (skipAir && (b.getId() == null || Block.isAirId(b.getId())))) continue;
                    finalState.put(BlockPos3i.of(x + dx, y + dy, z + dz), b);
                    placed++;
                }
            }
        }
        for (Map.Entry<BlockPos3i, Block> e : finalState.entrySet()) context.getSession().setBlock(e.getKey(), e.getValue());

        final int movedCount = placed;
        final int[] np1 = moveSelection ? new int[]{context.getSelectionPos1().getX() + dx, context.getSelectionPos1().getY() + dy, context.getSelectionPos1().getZ() + dz} : null;
        final int[] np2 = moveSelection ? new int[]{context.getSelectionPos2().getX() + dx, context.getSelectionPos2().getY() + dy, context.getSelectionPos2().getZ() + dz} : null;

        return context.getSession().commit().thenApply(result -> new CommandResult(
            true,
            String.format("Moved %d blocks by (%d,%d,%d)", movedCount, dx, dy, dz),
            np1, np2
        ));
    }

    private static int[] directionVector(String dir) {
        if (dir == null) dir = "south";
        switch (dir.toLowerCase(Locale.ROOT)) {
            case "north": case "n": return new int[]{0, 0, -1};
            case "south": case "s": return new int[]{0, 0, 1};
            case "east":  case "e": return new int[]{1, 0, 0};
            case "west":  case "w": return new int[]{-1, 0, 0};
            case "up":    case "u": return new int[]{0, 1, 0};
            case "down":  case "d": return new int[]{0, -1, 0};
            default: return null;
        }
    }

    @Override
    public String getUsageMessage() {
        return "Usage: move <count> [direction] [-s] [-a]\nExample: move 5 up -s";
    }
}
