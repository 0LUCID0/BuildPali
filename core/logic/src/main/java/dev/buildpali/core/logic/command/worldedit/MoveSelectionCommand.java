package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Move selection command.
 * Usage: move <count> [direction] [-s]
 */
public class MoveSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "move";
    }

    @Override
    public String getPatternString() {
        return "^move\\s+(\\d+)(?:\\s+(\\w+))?(?:\\s+(-s))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(new CommandResult(false, 
                "No selection! Use /bp pos1 and /bp pos2 to make a selection"));
        }

        int count = Integer.parseInt(context.getGroup(1));
        String direction = context.getGroup(2) != null ? context.getGroup(2) : "me";
        boolean moveSelection = context.getGroup(3) != null;

        int[] dv = directionVector(direction);
        if (dv == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, 
                "Unknown direction: " + direction + ". Use north/south/east/west/up/down"));
        }

        SelectionBounds bounds = context.getBounds();
        int dx = dv[0] * count, dy = dv[1] * count, dz = dv[2] * count;
        int sizeX = bounds.maxX() - bounds.minX() + 1;
        int sizeY = bounds.maxY() - bounds.minY() + 1;
        int sizeZ = bounds.maxZ() - bounds.minZ() + 1;

        // 1. Snapshot
        Block[][][] snap = new Block[sizeX][sizeY][sizeZ];
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    snap[x - bounds.minX()][y - bounds.minY()][z - bounds.minZ()] =
                        context.getWorldAccess().getBlock(BlockPos3i.of(x, y, z));
                }
            }
        }

        Block air = context.getBlockProvider().getBlock("minecraft:air");
        // 2. Clear source
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    if (air != null) {
                        context.getSession().setBlock(BlockPos3i.of(x, y, z), air);
                    }
                }
            }
        }

        // 3. Place at destination
        int placed = 0;
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    Block b = snap[x - bounds.minX()][y - bounds.minY()][z - bounds.minZ()];
                    if (b != null) {
                        context.getSession().setBlock(BlockPos3i.of(x + dx, y + dy, z + dz), b);
                        placed++;
                    }
                }
            }
        }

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
        switch (dir.toLowerCase(java.util.Locale.ROOT)) {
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
        return "Usage: move <count> [direction] [-s]\nExample: move 5 up -s";
    }
}
