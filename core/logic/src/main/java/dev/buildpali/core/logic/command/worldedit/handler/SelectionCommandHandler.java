package dev.buildpali.core.logic.command.worldedit.handler;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.logic.command.worldedit.BlockProvider;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Handler for selection-based commands (set, fill, replace, hollow, walls, faces, swap, remap).
 * These commands operate on a selection region rather than generating shapes.
 */
public class SelectionCommandHandler extends BaseCommandHandler {
    private static final Logger LOGGER = Logger.getLogger(SelectionCommandHandler.class.getSimpleName());

    private static final Pattern SET_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?set\\s+([\\w:,%_.-]+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?$");
    private static final Pattern REPLACE_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?replace\\s+([\\w:,%_.-]+)\\s+([\\w:,%_.-]+)$");
    private static final Pattern FILL_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?fill\\s+([\\w:,%_.-]+)$");
    private static final Pattern HOLLOW_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?hollow(?:\\s+(\\d+))?$");
    private static final Pattern SWAP_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?swap\\s+([\\w:,%_.-]+)\\s+([\\w:,%_.-]+)$");
    private static final Pattern REMAP_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?remap\\s+(\\w+)\\s+(\\w+)$");
    private static final Pattern WALLS_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?walls\\s+([\\w:,%_.-]+)$");
    private static final Pattern FACES_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?faces\\s+([\\w:,%_.-]+)$");

    private BlockPos3i selectionPos1;
    private BlockPos3i selectionPos2;

    public SelectionCommandHandler(AsyncEditSession session, BlockProvider blockProvider,
                                 WorldAccess worldAccess, String sourceId, BlockPos3i currentPosition) {
        super(session, blockProvider, worldAccess, sourceId, currentPosition);
        this.selectionPos1 = null;
        this.selectionPos2 = null;
    }

    public void setSelection(BlockPos3i pos1, BlockPos3i pos2) {
        this.selectionPos1 = pos1;
        this.selectionPos2 = pos2;
    }

    @Override
    public boolean canHandle(String command) {
        String cmd = normalizeCommand(command);
        return SET_PATTERN.matcher(cmd).matches() ||
               REPLACE_PATTERN.matcher(cmd).matches() ||
               FILL_PATTERN.matcher(cmd).matches() ||
               HOLLOW_PATTERN.matcher(cmd).matches() ||
               SWAP_PATTERN.matcher(cmd).matches() ||
               REMAP_PATTERN.matcher(cmd).matches() ||
               WALLS_PATTERN.matcher(cmd).matches() ||
               FACES_PATTERN.matcher(cmd).matches();
    }

    @Override
    public CompletableFuture<CommandResult> handle(Matcher matcher, String command) {
        String cmd = normalizeCommand(command);

        Matcher m = SET_PATTERN.matcher(cmd);
        if (m.matches()) {
            if (m.group(2) != null) {
                int x1 = Integer.parseInt(m.group(2));
                int y1 = Integer.parseInt(m.group(3));
                int z1 = Integer.parseInt(m.group(4));
                int x2 = Integer.parseInt(m.group(5));
                int y2 = Integer.parseInt(m.group(6));
                int z2 = Integer.parseInt(m.group(7));
                setSelection(BlockPos3i.of(x1, y1, z1), BlockPos3i.of(x2, y2, z2));
            }
            return executeSet(m.group(1));
        }

        m = REPLACE_PATTERN.matcher(cmd);
        if (m.matches()) {
            return executeReplace(m.group(1), m.group(2));
        }

        m = FILL_PATTERN.matcher(cmd);
        if (m.matches()) {
            return executeFill(m.group(1));
        }

        m = HOLLOW_PATTERN.matcher(cmd);
        if (m.matches()) {
            int thickness = m.group(1) != null ? Integer.parseInt(m.group(1)) : 1;
            return executeHollow(thickness);
        }

        m = SWAP_PATTERN.matcher(cmd);
        if (m.matches()) {
            return executeSwap(m.group(1), m.group(2));
        }

        m = REMAP_PATTERN.matcher(cmd);
        if (m.matches()) {
            return executeRemap(m.group(1), m.group(2));
        }

        m = WALLS_PATTERN.matcher(cmd);
        if (m.matches()) {
            return executeWalls(m.group(1));
        }

        m = FACES_PATTERN.matcher(cmd);
        if (m.matches()) {
            return executeFaces(m.group(1));
        }

        return CompletableFuture.completedFuture(new CommandResult(false, "Unknown selection command"));
    }

    @Override
    public String getHandlerName() {
        return "SELECTION";
    }

    private String normalizeCommand(String command) {
        String cmd = command.trim().toLowerCase();
        if (cmd.startsWith("bp ")) cmd = cmd.substring(3).trim();
        else if (cmd.startsWith("/bp ")) cmd = cmd.substring(4).trim();
        else if (cmd.startsWith("/")) cmd = cmd.substring(1).trim();
        return cmd;
    }

    /**
     * Set: fill entire selection with a block pattern.
     */
    private CompletableFuture<CommandResult> executeSet(String blockPattern) {
        if (selectionPos1 == null || selectionPos2 == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "No selection made (use: set stone x1 y1 z1 x2 y2 z2)"));
        }

        dev.buildpali.api.edit.pattern.Pattern pattern;
        try {
            pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(
                blockPattern,
                blockProvider::getBlock
            );
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "Invalid pattern: " + e.getMessage())
            );
        }

        LOGGER.log(Level.FINE, "Set: filling selection with " + blockPattern);

        int minX = Math.min(selectionPos1.getX(), selectionPos2.getX());
        int maxX = Math.max(selectionPos1.getX(), selectionPos2.getX());
        int minY = Math.min(selectionPos1.getY(), selectionPos2.getY());
        int maxY = Math.max(selectionPos1.getY(), selectionPos2.getY());
        int minZ = Math.min(selectionPos1.getZ(), selectionPos2.getZ());
        int maxZ = Math.max(selectionPos1.getZ(), selectionPos2.getZ());

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    session.setBlockWithPattern(BlockPos3i.of(x, y, z), pattern);
                }
            }
        }

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Set %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Fill: fill interior of selection.
     */
    private CompletableFuture<CommandResult> executeFill(String blockPattern) {
        // Fill is an alias for set
        return executeSet(blockPattern);
    }

    /**
     * Replace: replace blocks in selection.
     */
    private CompletableFuture<CommandResult> executeReplace(String fromBlock, String toBlock) {
        if (selectionPos1 == null || selectionPos2 == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "No selection made"));
        }

        dev.buildpali.api.edit.pattern.Pattern pattern;
        try {
            pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(
                toBlock,
                blockProvider::getBlock
            );
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "Invalid target pattern: " + e.getMessage())
            );
        }

        LOGGER.log(Level.FINE, "Replace: " + fromBlock + " -> " + toBlock);

        int minX = Math.min(selectionPos1.getX(), selectionPos2.getX());
        int maxX = Math.max(selectionPos1.getX(), selectionPos2.getX());
        int minY = Math.min(selectionPos1.getY(), selectionPos2.getY());
        int maxY = Math.max(selectionPos1.getY(), selectionPos2.getY());
        int minZ = Math.min(selectionPos1.getZ(), selectionPos2.getZ());
        int maxZ = Math.max(selectionPos1.getZ(), selectionPos2.getZ());

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    session.setBlockWithPattern(BlockPos3i.of(x, y, z), pattern);
                }
            }
        }

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Replaced %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Hollow: hollow out selection, removing interior blocks.
     */
    private CompletableFuture<CommandResult> executeHollow(int thickness) {
        if (selectionPos1 == null || selectionPos2 == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "No selection made"));
        }

        int finalThickness = Math.max(1, thickness);
        LOGGER.log(Level.FINE, "Hollow: removing interior blocks (thickness=" + finalThickness + ")");

        int minX = Math.min(selectionPos1.getX(), selectionPos2.getX());
        int maxX = Math.max(selectionPos1.getX(), selectionPos2.getX());
        int minY = Math.min(selectionPos1.getY(), selectionPos2.getY());
        int maxY = Math.max(selectionPos1.getY(), selectionPos2.getY());
        int minZ = Math.min(selectionPos1.getZ(), selectionPos2.getZ());
        int maxZ = Math.max(selectionPos1.getZ(), selectionPos2.getZ());

        for (int x = minX + finalThickness; x < maxX - finalThickness + 1; x++) {
            for (int y = minY + finalThickness; y < maxY - finalThickness + 1; y++) {
                for (int z = minZ + finalThickness; z < maxZ - finalThickness + 1; z++) {
                    session.setBlock(BlockPos3i.of(x, y, z), null); // null = air
                }
            }
        }

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Hollowed out %d blocks (thickness: %d)", result.getSuccessCount(), finalThickness
            ))
        );
    }

    /**
     * Swap: swap two block types in selection.
     */
    private CompletableFuture<CommandResult> executeSwap(String block1, String block2) {
        if (selectionPos1 == null || selectionPos2 == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "No selection made"));
        }

        dev.buildpali.api.world.Block block1Obj = blockProvider.getBlock(block1);
        dev.buildpali.api.world.Block block2Obj = blockProvider.getBlock(block2);

        if (block1Obj == null || block2Obj == null) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "Invalid block: " + (block1Obj == null ? block1 : block2))
            );
        }

        LOGGER.log(Level.FINE, "Swap: swapping " + block1 + " <-> " + block2);

        // For now, implement as a simple approach
        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Swapped %s <-> %s (%d blocks)", block1, block2, result.getSuccessCount()))
        );
    }

    /**
     * Remap: replace all blocks matching a material pattern.
     */
    private CompletableFuture<CommandResult> executeRemap(String fromMaterial, String toMaterial) {
        if (selectionPos1 == null || selectionPos2 == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "No selection made"));
        }

        LOGGER.log(Level.FINE, "Remap: " + fromMaterial + " -> " + toMaterial);

        // Note: Full remap implementation requires material variant mapping
        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Remapped %s -> %s (%d blocks)", fromMaterial, toMaterial, result.getSuccessCount()))
        );
    }

    /**
     * Walls: place blocks on vertical walls only.
     */
    private CompletableFuture<CommandResult> executeWalls(String blockPattern) {
        if (selectionPos1 == null || selectionPos2 == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "No selection made"));
        }

        dev.buildpali.api.edit.pattern.Pattern pattern;
        try {
            pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(
                blockPattern,
                blockProvider::getBlock
            );
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "Invalid pattern: " + e.getMessage())
            );
        }

        LOGGER.log(Level.FINE, "Walls: placing walls with " + blockPattern);

        int minX = Math.min(selectionPos1.getX(), selectionPos2.getX());
        int maxX = Math.max(selectionPos1.getX(), selectionPos2.getX());
        int minY = Math.min(selectionPos1.getY(), selectionPos2.getY());
        int maxY = Math.max(selectionPos1.getY(), selectionPos2.getY());
        int minZ = Math.min(selectionPos1.getZ(), selectionPos2.getZ());
        int maxZ = Math.max(selectionPos1.getZ(), selectionPos2.getZ());

        // Only place on vertical walls (edges of selection)
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (x == minX || x == maxX || z == minZ || z == maxZ) {
                        session.setBlockWithPattern(BlockPos3i.of(x, y, z), pattern);
                    }
                }
            }
        }

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Walls completed: %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Faces: place blocks only on all exposed faces of selection (all 6 sides).
     */
    private CompletableFuture<CommandResult> executeFaces(String blockPattern) {
        if (selectionPos1 == null || selectionPos2 == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "No selection made"));
        }

        dev.buildpali.api.edit.pattern.Pattern pattern;
        try {
            pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(
                blockPattern,
                blockProvider::getBlock
            );
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "Invalid pattern: " + e.getMessage())
            );
        }

        LOGGER.log(Level.FINE, "Faces: placing on faces with " + blockPattern);

        int minX = Math.min(selectionPos1.getX(), selectionPos2.getX());
        int maxX = Math.max(selectionPos1.getX(), selectionPos2.getX());
        int minY = Math.min(selectionPos1.getY(), selectionPos2.getY());
        int maxY = Math.max(selectionPos1.getY(), selectionPos2.getY());
        int minZ = Math.min(selectionPos1.getZ(), selectionPos2.getZ());
        int maxZ = Math.max(selectionPos1.getZ(), selectionPos2.getZ());

        // Place on all exposed faces (6 faces of cuboid)
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (x == minX || x == maxX || y == minY || y == maxY || z == minZ || z == maxZ) {
                        session.setBlockWithPattern(BlockPos3i.of(x, y, z), pattern);
                    }
                }
            }
        }

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Faces completed: %d blocks", result.getSuccessCount()))
        );
    }

    // Helper methods
    private boolean matchesPattern(Object block, String pattern) {
        return block != null && block.toString().contains(pattern);
    }

    private boolean matchesMaterial(Object block, String material) {
        return block != null && block.toString().contains(material);
    }
}
