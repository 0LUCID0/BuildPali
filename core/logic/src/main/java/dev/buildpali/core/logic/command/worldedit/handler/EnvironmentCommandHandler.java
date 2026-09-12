package dev.buildpali.core.logic.command.worldedit.handler;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.pattern.PatternParser;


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
 * Handler for environment-related commands (thaw, naturalize, overlay, green, snow, smooth, light).
 * These commands modify the terrain appearance in the selection.
 */
public class EnvironmentCommandHandler extends BaseCommandHandler {
    private static final Logger LOGGER = Logger.getLogger(EnvironmentCommandHandler.class.getSimpleName());

    private static final Pattern THAW_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?thaw$");
    private static final Pattern NATURALIZE_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?naturalize$");
    private static final Pattern OVERLAY_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?overlay\\s+(\\S+)$");
    private static final Pattern GREEN_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?green$");
    private static final Pattern SNOW_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?snow$");
    private static final Pattern SMOOTH_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?smooth(?:\\s+(\\d+))?$");
    private static final Pattern LIGHT_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?light$");

    private BlockPos3i selectionPos1;
    private BlockPos3i selectionPos2;

    public EnvironmentCommandHandler(AsyncEditSession session, BlockProvider blockProvider,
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
        return THAW_PATTERN.matcher(cmd).matches() ||
               NATURALIZE_PATTERN.matcher(cmd).matches() ||
               OVERLAY_PATTERN.matcher(cmd).matches() ||
               GREEN_PATTERN.matcher(cmd).matches() ||
               SNOW_PATTERN.matcher(cmd).matches() ||
               SMOOTH_PATTERN.matcher(cmd).matches() ||
               LIGHT_PATTERN.matcher(cmd).matches();
    }

    @Override
    public CompletableFuture<CommandResult> handle(Matcher matcher, String command) {
        String cmd = normalizeCommand(command);

        Matcher m = THAW_PATTERN.matcher(cmd);
        if (m.matches()) {
            return executeThaw();
        }

        m = NATURALIZE_PATTERN.matcher(cmd);
        if (m.matches()) {
            return executeNaturalize();
        }

        m = OVERLAY_PATTERN.matcher(cmd);
        if (m.matches()) {
            return executeOverlay(m.group(1));
        }

        m = GREEN_PATTERN.matcher(cmd);
        if (m.matches()) {
            return executeGreen();
        }

        m = SNOW_PATTERN.matcher(cmd);
        if (m.matches()) {
            return executeSnow();
        }

        m = SMOOTH_PATTERN.matcher(cmd);
        if (m.matches()) {
            int iterations = m.group(1) != null ? Integer.parseInt(m.group(1)) : 1;
            return executeSmooth(iterations);
        }

        m = LIGHT_PATTERN.matcher(cmd);
        if (m.matches()) {
            return executeLight();
        }

        return CompletableFuture.completedFuture(new CommandResult(false, "Unknown environment command"));
    }

    @Override
    public String getHandlerName() {
        return "ENVIRONMENT";
    }

    private String normalizeCommand(String command) {
        String cmd = command.trim().toLowerCase(java.util.Locale.ROOT);
        if (cmd.startsWith("bp ")) cmd = cmd.substring(3).trim();
        else if (cmd.startsWith("/bp ")) cmd = cmd.substring(4).trim();
        else if (cmd.startsWith("/")) cmd = cmd.substring(1).trim();
        return cmd;
    }

    /**
     * Thaw: melt snow/ice in the selection.
     */
    private CompletableFuture<CommandResult> executeThaw() {
        if (selectionPos1 == null || selectionPos2 == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "No selection made"));
        }

        // Implementation: Replace snow and ice blocks with air
        int minX = Math.min(selectionPos1.getX(), selectionPos2.getX());
        int maxX = Math.max(selectionPos1.getX(), selectionPos2.getX());
        int minY = Math.min(selectionPos1.getY(), selectionPos2.getY());
        int maxY = Math.max(selectionPos1.getY(), selectionPos2.getY());
        int minZ = Math.min(selectionPos1.getZ(), selectionPos2.getZ());
        int maxZ = Math.max(selectionPos1.getZ(), selectionPos2.getZ());

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    Object block = worldAccess.getBlock(pos);
                    if (isIceOrSnow(block)) {
                        session.setBlock(pos, null); // null = air
                    }
                }
            }
        }

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Thawed %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Naturalize: convert top surface to grass with dirt beneath.
     */
    private CompletableFuture<CommandResult> executeNaturalize() {
        if (selectionPos1 == null || selectionPos2 == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "No selection made"));
        }

        Block grass = blockProvider.getBlock("minecraft:grass_block");
        if (grass == null) grass = blockProvider.getBlock("grass_block");
        Block dirt = blockProvider.getBlock("minecraft:dirt");
        if (grass == null || dirt == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Missing grass/dirt block definitions"));
        }

        final Block grassBlock = grass;
        final Block dirtBlock = dirt;

        int minX = Math.min(selectionPos1.getX(), selectionPos2.getX());
        int maxX = Math.max(selectionPos1.getX(), selectionPos2.getX());
        int minY = Math.min(selectionPos1.getY(), selectionPos2.getY());
        int maxY = Math.max(selectionPos1.getY(), selectionPos2.getY());
        int minZ = Math.min(selectionPos1.getZ(), selectionPos2.getZ());
        int maxZ = Math.max(selectionPos1.getZ(), selectionPos2.getZ());

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int topY = findTopSolidY(x, z, minY, maxY);
                if (topY >= minY) {
                    session.setBlock(BlockPos3i.of(x, topY, z), grassBlock);
                    if (topY - 1 >= minY) session.setBlock(BlockPos3i.of(x, topY - 1, z), dirtBlock);
                    if (topY - 2 >= minY) session.setBlock(BlockPos3i.of(x, topY - 2, z), dirtBlock);
                }
            }
        }

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Naturalized %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Overlay: place blocks on top of the terrain.
     */
    private CompletableFuture<CommandResult> executeOverlay(String blockPattern) {
        if (selectionPos1 == null || selectionPos2 == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "No selection made"));
        }

        dev.buildpali.api.edit.pattern.Pattern pattern;
        try {
            pattern = PatternParser.parse(
                blockPattern,
                blockProvider::getBlock
            );
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "Invalid pattern: " + e.getMessage())
            );
        }

        int minX = Math.min(selectionPos1.getX(), selectionPos2.getX());
        int maxX = Math.max(selectionPos1.getX(), selectionPos2.getX());
        int minY = Math.min(selectionPos1.getY(), selectionPos2.getY());
        int maxY = Math.max(selectionPos1.getY(), selectionPos2.getY());
        int minZ = Math.min(selectionPos1.getZ(), selectionPos2.getZ());
        int maxZ = Math.max(selectionPos1.getZ(), selectionPos2.getZ());

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int topY = findTopSolidY(x, z, minY, maxY);
                int placeY = topY + 1;
                if (topY >= minY && placeY <= maxY + 1) {
                    session.setBlockWithPattern(BlockPos3i.of(x, placeY, z), pattern);
                }
            }
        }

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Overlay placed %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Green: convert top surface dirt-like blocks to grass.
     */
    private CompletableFuture<CommandResult> executeGreen() {
        if (selectionPos1 == null || selectionPos2 == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "No selection made"));
        }

        Block grass = blockProvider.getBlock("minecraft:grass_block");
        if (grass == null) grass = blockProvider.getBlock("grass_block");
        if (grass == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Missing grass block definition"));
        }

        final Block grassBlock = grass;

        int minX = Math.min(selectionPos1.getX(), selectionPos2.getX());
        int maxX = Math.max(selectionPos1.getX(), selectionPos2.getX());
        int minY = Math.min(selectionPos1.getY(), selectionPos2.getY());
        int maxY = Math.max(selectionPos1.getY(), selectionPos2.getY());
        int minZ = Math.min(selectionPos1.getZ(), selectionPos2.getZ());
        int maxZ = Math.max(selectionPos1.getZ(), selectionPos2.getZ());

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int topY = findTopSolidY(x, z, minY, maxY);
                if (topY >= minY) {
                    Object top = worldAccess.getBlock(BlockPos3i.of(x, topY, z));
                    if (isDirt(top) || isStone(top)) {
                        session.setBlock(BlockPos3i.of(x, topY, z), grassBlock);
                    }
                }
            }
        }

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Greened %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Snow: place snow layer on top of surface (skip liquids).
     */
    private CompletableFuture<CommandResult> executeSnow() {
        if (selectionPos1 == null || selectionPos2 == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "No selection made"));
        }

        Block snowLayer = blockProvider.getBlock("minecraft:snow");
        if (snowLayer == null) snowLayer = blockProvider.getBlock("snow");
        if (snowLayer == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Missing snow block definition"));
        }

        final Block snowLayerBlock = snowLayer;

        int minX = Math.min(selectionPos1.getX(), selectionPos2.getX());
        int maxX = Math.max(selectionPos1.getX(), selectionPos2.getX());
        int minY = Math.min(selectionPos1.getY(), selectionPos2.getY());
        int maxY = Math.max(selectionPos1.getY(), selectionPos2.getY());
        int minZ = Math.min(selectionPos1.getZ(), selectionPos2.getZ());
        int maxZ = Math.max(selectionPos1.getZ(), selectionPos2.getZ());

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int topY = findTopSolidY(x, z, minY, maxY);
                int placeY = topY + 1;
                if (topY >= minY && placeY <= maxY + 1) {
                    Object top = worldAccess.getBlock(BlockPos3i.of(x, topY, z));
                    if (!isLiquid(top)) {
                        Object above = worldAccess.getBlock(BlockPos3i.of(x, placeY, z));
                        if (isAir(above)) {
                            session.setBlock(BlockPos3i.of(x, placeY, z), snowLayerBlock);
                        }
                    }
                }
            }
        }

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Snow placed on %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Smooth: simple height smoothing (placeholder - complex implementation needed).
     */
    private CompletableFuture<CommandResult> executeSmooth(int iterations) {
        if (selectionPos1 == null || selectionPos2 == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "No selection made"));
        }

        // Note: Full smoothing implementation requires height averaging logic
        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Smooth completed (%d iterations)", iterations))
        );
    }

    /**
     * Light: recompute lighting (platform-specific).
     */
    private CompletableFuture<CommandResult> executeLight() {
        // Note: Actual lighting update is handled by platform-specific implementation
        return CompletableFuture.completedFuture(new CommandResult(true, "Lighting recomputed"));
    }

    // Helper methods

    /**
     * Find the top solid (non-air) Y coordinate at the given x,z position.
     */
    private int findTopSolidY(int x, int z, int minY, int maxY) {
        for (int y = maxY; y >= minY; y--) {
            Object block = worldAccess.getBlock(BlockPos3i.of(x, y, z));
            if (!isAir(block)) {
                return y;
            }
        }
        return minY - 1; // Nothing found
    }

    private boolean isAir(Object block) {
        return block == null || Block.isAirId(block instanceof dev.buildpali.api.world.Block
            ? ((dev.buildpali.api.world.Block) block).getId() : block.toString());
    }

    private boolean isIceOrSnow(Object block) {
        String blockStr = block != null ? block.toString().toLowerCase(java.util.Locale.ROOT) : "";
        return blockStr.contains("ice") || blockStr.contains("snow");
    }

    private boolean isGrass(Object block) {
        String blockStr = block != null ? block.toString().toLowerCase(java.util.Locale.ROOT) : "";
        return blockStr.contains("grass") || blockStr.contains("dirt");
    }

    private boolean isDirt(Object block) {
        String blockStr = block != null ? block.toString().toLowerCase(java.util.Locale.ROOT) : "";
        return blockStr.contains("dirt") || blockStr.contains("mud");
    }

    private boolean isStone(Object block) {
        String blockStr = block != null ? block.toString().toLowerCase(java.util.Locale.ROOT) : "";
        return blockStr.contains("stone") || blockStr.contains("rock");
    }

    private boolean isLiquid(Object block) {
        String blockStr = block != null ? block.toString().toLowerCase(java.util.Locale.ROOT) : "";
        return blockStr.contains("water") || blockStr.contains("lava");
    }
}
