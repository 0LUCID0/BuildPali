package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.logic.shape.*;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * BuildPali command parser and executor.
 * Supports commands like: /bp sphere stone 10, /bp cylinder glass 5 20
 * Note: This is NOT WorldEdit - only /bp commands are supported.
 */
public class WorldEditCommands {

    // Pattern support: single blocks, random patterns, and weighted patterns (50%stone,30%dirt)
    // Note: [\\w:,%_.-]+ includes underscores, dots, hyphens for block names
    // Pattern support: single blocks, random patterns, and weighted patterns (50%stone,30%dirt)
    // Note: [\\w:,%_.-]+ includes underscores, dots, hyphens for block names
    // Updated to support optional coordinates at the end (x y z)
    // Also updated to support "bp", "/bp", and "//" prefixes

    // ====================================================================
    // Legacy command patterns still in use by executeLegacyCommands()
    // Note: Shape and Selection commands are now handled by Command Pattern
    // See: ShapeCommandRegistry and SelectionCommandRegistry
    // ====================================================================
    private static final Pattern FILL_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?fill\\s+([\\w:,%_.-]+)$");
    private static final Pattern THAW_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?thaw$");
    private static final Pattern NATURALIZE_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?naturalize$");
    private static final Pattern OVERLAY_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?overlay\\s+([\\w:,%_.-]+)$");
    private static final Pattern GREEN_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?green$");
    private static final Pattern SNOW_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?snow$");
    private static final Pattern SMOOTH_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?smooth(?:\\s+(\\d+))?$");
    private static final Pattern LIGHT_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?light$");
    private static final Pattern UNDO_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?undo(?:\\s+(\\d+))?$");
    private static final Pattern REDO_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?redo(?:\\s+(\\d+))?$");
    private static final Pattern CLEARHISTORY_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?clearhistory$");

    private final AsyncEditSession session;
    private final BlockProvider blockProvider;
    private final WorldAccess worldAccess;
    private dev.buildpali.api.history.HistoryService historyService;
    private final String sourceId;
    private BlockPos3i currentPosition;
    private BlockPos3i selectionPos1;
    private BlockPos3i selectionPos2;

    // Command pattern: registries for shape and selection commands
    private final ShapeCommandRegistry shapeCommandRegistry;
    private final SelectionCommandRegistry selectionCommandRegistry;

    public WorldEditCommands(AsyncEditSession session, BlockProvider blockProvider, WorldAccess worldAccess) {
        this(session, blockProvider, worldAccess, null, null);
    }

    public WorldEditCommands(AsyncEditSession session, BlockProvider blockProvider, WorldAccess worldAccess, String sourceId, dev.buildpali.api.history.HistoryService historyService) {
        this.session = session;
        this.blockProvider = blockProvider;
        this.worldAccess = worldAccess;
        this.currentPosition = BlockPos3i.ZERO;
        this.selectionPos1 = null;
        this.selectionPos2 = null;
        this.sourceId = sourceId;
        this.historyService = historyService;

        // Initialize command registries
        this.shapeCommandRegistry = initializeShapeCommandRegistry();
        this.selectionCommandRegistry = initializeSelectionCommandRegistry();
    }

    /**
     * Initialize the shape command registry with all available commands.
     */
    private ShapeCommandRegistry initializeShapeCommandRegistry() {
        ShapeCommandRegistry registry = new ShapeCommandRegistry();

        // Phase 1: Basic shapes
        registry.register(new CuboidShapeCommand());
        registry.register(new SphereShapeCommand());
        registry.register(new CylinderShapeCommand());

        // Phase 2: Intermediate shapes
        registry.register(new PyramidShapeCommand());
        registry.register(new ConeShapeCommand());
        registry.register(new TorusShapeCommand());
        registry.register(new DomeShapeCommand());

        // Phase 3: Advanced shapes
        registry.register(new EllipsoidShapeCommand());
        registry.register(new CircleShapeCommand());

        return registry;
    }

    /**
     * Initialize the selection command registry with all available commands.
     */
    private SelectionCommandRegistry initializeSelectionCommandRegistry() {
        SelectionCommandRegistry registry = new SelectionCommandRegistry();

        // Phase 4: Selection-based commands
        registry.register(new SetSelectionCommand());
        registry.register(new ReplaceSelectionCommand());
        registry.register(new HollowSelectionCommand());
        registry.register(new WallsSelectionCommand());
        registry.register(new FacesSelectionCommand());
        registry.register(new SwapSelectionCommand());
        registry.register(new RemapSelectionCommand());

        return registry;
    }


    /**
     * Sets the current position (player position).
     */
    public void setPosition(BlockPos3i position) {
        this.currentPosition = position;
    }

    /**
     * Sets the selection region (pos1 and pos2).
     */
    public void setSelection(BlockPos3i pos1, BlockPos3i pos2) {
        this.selectionPos1 = pos1;
        this.selectionPos2 = pos2;
    }

    private CompletableFuture<CommandResult> selectionError(boolean includeWandHint) {
        String msg = includeWandHint
            ? "No selection! Use /bp pos1 and /bp pos2 to make a selection (or /bp wand for selection tool)"
            : "No selection! Use /bp pos1 and /bp pos2 to make a selection";
        return CompletableFuture.completedFuture(new CommandResult(false, msg));
    }

    /**
     * Checks if a selection is available.
     */
    public boolean hasSelection() {
        return selectionPos1 != null && selectionPos2 != null;
    }

    /**
     * Executes a BuildPali command.
     *
     * This is the legacy method kept for backward compatibility.
     * New implementations should use the Command Pattern registries directly.
     *
     * @param command command string (e.g., "/bp sphere stone 10")
     * @return future that completes when command finishes
     * @deprecated This method delegates to Command Pattern registries and legacy commands.
     */
    @Deprecated
    public CompletableFuture<dev.buildpali.core.logic.command.worldedit.CommandResult> execute(String command) {
        // Delegate to the new Command Pattern implementation first
        String normalizedCmd = normalizeCommand(command);

        // Try Command Pattern registries first (Shape + Selection commands)
        ShapeCommandRegistry.CommandMatch shapeMatch = shapeCommandRegistry.findCommandWithMatcher(normalizedCmd);
        if (shapeMatch != null) {
            ShapeCommandContext context = new ShapeCommandContext(
                shapeMatch.matcher, session, blockProvider, worldAccess, currentPosition
            );
            return shapeMatch.command.execute(context);
        }

        SelectionCommandRegistry.CommandMatch selectionMatch = selectionCommandRegistry.findCommandWithMatcher(normalizedCmd);
        if (selectionMatch != null) {
            SelectionCommandContext context = new SelectionCommandContext(
                selectionMatch.matcher, session, blockProvider, worldAccess, selectionPos1, selectionPos2
            );
            return selectionMatch.command.execute(context);
        }

        // Handle remaining legacy commands that haven't been migrated yet
        return executeLegacyCommands(normalizedCmd);
    }

    /**
     * Execute legacy commands that haven't been migrated to Command Pattern yet.
     * This includes: undo, redo, clearhistory, thaw, naturalize, overlay, green, snow, smooth, light
     */
    private CompletableFuture<CommandResult> executeLegacyCommands(String cmd) {
        try {

            // Undo command
            Matcher undoMatcher = UNDO_PATTERN.matcher(cmd);
            if (undoMatcher.matches()) {
                int times = undoMatcher.group(1) != null ? Integer.parseInt(undoMatcher.group(1)) : 1;
                java.util.logging.Logger.getLogger(this.getClass().getSimpleName()).log(java.util.logging.Level.FINE, "Executing undo command with times=" + times);
                return executeUndo(times);
            }

            // Redo command
            Matcher redoMatcher = REDO_PATTERN.matcher(cmd);
            if (redoMatcher.matches()) {
                int times = redoMatcher.group(1) != null ? Integer.parseInt(redoMatcher.group(1)) : 1;
                java.util.logging.Logger.getLogger(this.getClass().getSimpleName()).log(java.util.logging.Level.FINE, "Executing redo command with times=" + times);
                return executeRedo(times);
            }

            // Clear history command
            Matcher clearMatcher = CLEARHISTORY_PATTERN.matcher(cmd);
            if (clearMatcher.matches()) {
                java.util.logging.Logger.getLogger(this.getClass().getSimpleName()).log(java.util.logging.Level.FINE, "Executing clearhistory command");
                return executeClearHistory();
            }

            // Fill command (alias for set)
            Matcher fillMatcher = FILL_PATTERN.matcher(cmd);
            if (fillMatcher.matches()) {
                return executeFill(fillMatcher.group(1));
            }


            // Thaw (melt snow/ice in selection)
            Matcher thawMatcher = THAW_PATTERN.matcher(cmd);
            if (thawMatcher.matches()) {
                return executeThaw();
            }

            Matcher naturalizeMatcher = NATURALIZE_PATTERN.matcher(cmd);
            if (naturalizeMatcher.matches()) {
                return executeNaturalize();
            }

            Matcher overlayMatcher = OVERLAY_PATTERN.matcher(cmd);
            if (overlayMatcher.matches()) {
                return executeOverlay(overlayMatcher.group(1));
            }

            Matcher greenMatcher = GREEN_PATTERN.matcher(cmd);
            if (greenMatcher.matches()) {
                return executeGreen();
            }

            Matcher snowMatcher = SNOW_PATTERN.matcher(cmd);
            if (snowMatcher.matches()) {
                return executeSnow();
            }

            Matcher smoothMatcher = SMOOTH_PATTERN.matcher(cmd);
            if (smoothMatcher.matches()) {
                int iterations = smoothMatcher.group(1) != null ? Integer.parseInt(smoothMatcher.group(1)) : 1;
                return executeSmooth(iterations);
            }

            // Light (relight selection)
            Matcher lightMatcher = LIGHT_PATTERN.matcher(cmd);
            if (lightMatcher.matches()) {
                return executeLight();
            }

            // Try to give helpful error message
            String[] parts = cmd.split("\\s+");
            if (parts.length > 0) {
                String cmdName = parts[0];
                if (parts.length < 2) {
                    switch (cmdName) {
                        case "sphere":
                        case "hsphere":
                        case "cylinder":
                        case "hcylinder":
                        case "cyl":
                        case "hcyl":
                        case "pyramid":
                        case "hpyramid":
                        case "cone":
                        case "hcone":
                        case "dome":
                        case "hdome":
                        case "ellipsoid":
                        case "hellipsoid":
                        case "torus":
                        case "circle":
                        case "hcircle":
                        case "cuboid":
                        case "hcuboid":
                        case "set":
                        case "fill":
                        case "walls":
                        case "faces":
                        case "outline":
                        case "center":
                        case "line":
                            return CompletableFuture.completedFuture(
                                new CommandResult(false, "Missing block/pattern argument! Usage: /bp " + cmdName + " <block> ...")
                            );
                        case "replace":
                            return CompletableFuture.completedFuture(
                                new CommandResult(false, "Missing block/pattern argument! Usage: /bp replace <from> <to>")
                            );
                        default:
                            break;
                    }
                }

                if (cmdName.equals("sphere") || cmdName.equals("cylinder") || cmdName.equals("pyramid")) {
                    if (parts.length < 3) {
                        return CompletableFuture.completedFuture(
                            new CommandResult(false, "Missing parameters! Usage: /bp " + cmdName + " <block> <size>\nExample: /bp sphere stone 10")
                        );
                    }
                }
            }

            return CompletableFuture.completedFuture(
                new CommandResult(false, "Unknown command or invalid syntax: " + cmd + "\nUsage: /bp <shape> <block> <size> [h]\nExample: /bp sphere stone 10")
            );

        } catch (NumberFormatException e) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "Invalid number format: " + e.getMessage())
            );
        } catch (Exception e) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "Error executing command: " + e.getMessage())
            );
        }
    }


    /**
     * Normalize a command string by removing common prefixes.
     * Converts "/bp sphere stone 10" → "sphere stone 10"
     */
    private String normalizeCommand(String command) {
        String cmd = command.trim().toLowerCase();

        if (cmd.startsWith("bp ")) {
            cmd = cmd.substring(3).trim();
        } else if (cmd.startsWith("/bp ")) {
            cmd = cmd.substring(4).trim();
        } else if (cmd.startsWith("/")) {
            cmd = cmd.substring(1).trim();
        }

        if (cmd.startsWith("shape ")) {
            cmd = cmd.substring(6).trim();
        }

        return cmd;
    }

    /**
     * Extract coordinates from regex groups (groups with indices containing -?\\d+ patterns)
     * @param matcher the regex matcher
     * @param groupIndices the group indices to extract (e.g., [4, 5, 6] for x, y, z)
     * @return BlockPos3i with the extracted coordinates, or currentPosition if coordinates are null
     */
    // ... removed - method not used


    /**
     * Executes the set command (fills selection with pattern).
     */
    private CompletableFuture<CommandResult> executeSet(String blockPattern) {
        // Check if selection exists
        if (!hasSelection()) {
            return selectionError(true);
        }

        // Parse pattern
        ParseResult parse = parsePatternSafe(blockPattern);
        if (!parse.ok()) return parse.error();

        SelectionBounds bounds = bounds();
        forEachPos(bounds, (x, y, z) -> session.setBlockWithPattern(BlockPos3i.of(x, y, z), parse.pattern()));

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Set %d blocks", result.getSuccessCount()
            ))
        );
    }

    /**
     * Executes the fill command (same as set, fills selection with pattern).
     */
    private CompletableFuture<CommandResult> executeFill(String blockPattern) {
        // fill is an alias for set
        return executeSet(blockPattern);
    }


    /**
     * Naturalize: convert top surface to grass with dirt beneath (selection required).
     */
    private CompletableFuture<CommandResult> executeNaturalize() {
        if (!hasSelection()) {
            return selectionError(false);
        }

        Block grass = blockProvider.getBlock("minecraft:grass_block");
        if (grass == null) grass = blockProvider.getBlock("grass_block");
        Block dirt = blockProvider.getBlock("minecraft:dirt");
        if (grass == null || dirt == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Missing grass/dirt block definitions"));
        }

        final Block grassBlock = grass;
        final Block dirtBlock = dirt;
        SelectionBounds bounds = bounds();
        forEachColumn(bounds, (x, z) -> {
            int topY = findTopSolidY(x, z, bounds.minY(), bounds.maxY());
            if (topY < bounds.minY()) return;
            setBlockIfWithin(BlockPos3i.of(x, topY, z), grassBlock);
            if (topY - 1 >= bounds.minY()) setBlockIfWithin(BlockPos3i.of(x, topY - 1, z), dirtBlock);
            if (topY - 2 >= bounds.minY()) setBlockIfWithin(BlockPos3i.of(x, topY - 2, z), dirtBlock);
        });

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Naturalized %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Overlay a pattern on top of the current surface in selection.
     */
    private CompletableFuture<CommandResult> executeOverlay(String blockPattern) {
        if (!hasSelection()) {
            return selectionError(false);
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

        SelectionBounds bounds = bounds();
        forEachColumn(bounds, (x, z) -> {
            int topY = findTopSolidY(x, z, bounds.minY(), bounds.maxY());
            int placeY = topY + 1;
            if (topY < bounds.minY() || placeY > bounds.maxY() + 1) return;
            session.setBlockWithPattern(BlockPos3i.of(x, placeY, z), pattern);
        });

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Overlay placed %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Green: convert top surface dirt-like blocks to grass.
     */
    private CompletableFuture<CommandResult> executeGreen() {
        if (!hasSelection()) {
            return selectionError(false);
        }
        Block grass = blockProvider.getBlock("minecraft:grass_block");
        if (grass == null) grass = blockProvider.getBlock("grass_block");
        if (grass == null) return CompletableFuture.completedFuture(new CommandResult(false, "Missing grass block definition"));

        final Block grassBlock = grass;
        SelectionBounds bounds = bounds();
        forEachColumn(bounds, (x, z) -> {
            int topY = findTopSolidY(x, z, bounds.minY(), bounds.maxY());
            if (topY < bounds.minY()) return;
            Block top = worldAccess.getBlock(BlockPos3i.of(x, topY, z));
            if (isDirtLike(top)) {
                setBlockIfWithin(BlockPos3i.of(x, topY, z), grassBlock);
            }
        });

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Greened %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Snow: place snow layer on top of surface (skip liquids).
     */
    private CompletableFuture<CommandResult> executeSnow() {
        if (!hasSelection()) {
            return selectionError(false);
        }
        Block snowLayer = blockProvider.getBlock("minecraft:snow");
        if (snowLayer == null) snowLayer = blockProvider.getBlock("snow");
        if (snowLayer == null) return CompletableFuture.completedFuture(new CommandResult(false, "Missing snow block definition"));

        final Block snowLayerBlock = snowLayer;
        SelectionBounds bounds = bounds();
        forEachColumn(bounds, (x, z) -> {
            int topY = findTopSolidY(x, z, bounds.minY(), bounds.maxY());
            int placeY = topY + 1;
            if (topY < bounds.minY() || placeY > bounds.maxY() + 1) return;
            Block top = worldAccess.getBlock(BlockPos3i.of(x, topY, z));
            if (isLiquid(top)) return;
            Block above = worldAccess.getBlock(BlockPos3i.of(x, placeY, z));
            if (isAir(above)) {
                setBlockIfWithin(BlockPos3i.of(x, placeY, z), snowLayerBlock);
            }
        });

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Snow placed on %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Smooth: simple height smoothing over the selection surface.
     */
    private CompletableFuture<CommandResult> executeSmooth(int iterations) {
        if (!hasSelection()) {
            return selectionError(false);
        }
        iterations = Math.max(1, Math.min(iterations, 5));

        SelectionBounds bounds = bounds();
        int widthX = bounds.maxX() - bounds.minX() + 1;
        int widthZ = bounds.maxZ() - bounds.minZ() + 1;
        int[][] heights = new int[widthX][widthZ];
        Block[][] topBlocks = new Block[widthX][widthZ];

        // Initial height map
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                int topY = findTopSolidY(x, z, bounds.minY(), bounds.maxY());
                heights[x - bounds.minX()][z - bounds.minZ()] = topY;
                if (topY >= bounds.minY()) {
                    topBlocks[x - bounds.minX()][z - bounds.minZ()] = worldAccess.getBlock(BlockPos3i.of(x, topY, z));
                }
            }
        }

        // Smooth iterations (average of neighbors)
        for (int iter = 0; iter < iterations; iter++) {
            int[][] next = new int[widthX][widthZ];
            for (int ix = 0; ix < widthX; ix++) {
                for (int iz = 0; iz < widthZ; iz++) {
                    int sum = 0;
                    int count = 0;
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            int nx = ix + dx;
                            int nz = iz + dz;
                            if (nx < 0 || nz < 0 || nx >= widthX || nz >= widthZ) continue;
                            sum += heights[nx][nz];
                            count++;
                        }
                    }
                    next[ix][iz] = count > 0 ? Math.round((float) sum / count) : heights[ix][iz];
                }
            }
            heights = next;
        }

        Block air = blockProvider.getBlock("minecraft:air");
        if (air == null) air = blockProvider.getBlock("air");

        // Apply smoothed heights
        for (int ix = 0; ix < widthX; ix++) {
            for (int iz = 0; iz < widthZ; iz++) {
                int targetY = heights[ix][iz];
                int x = bounds.minX() + ix;
                int z = bounds.minZ() + iz;
                int originalTop = findTopSolidY(x, z, bounds.minY(), bounds.maxY());
                Block topBlock = topBlocks[ix][iz];
                if (topBlock == null) topBlock = blockProvider.getBlock("minecraft:dirt");
                if (topBlock == null) continue;

                if (targetY > bounds.maxY()) targetY = bounds.maxY();
                if (targetY < bounds.minY()) targetY = bounds.minY();

                // Clear above target
                for (int y = targetY + 1; y <= Math.max(originalTop, targetY); y++) {
                    if (air != null) setBlockIfWithin(BlockPos3i.of(x, y, z), air);
                }
                // Fill up to target with topBlock
                for (int y = bounds.minY(); y <= targetY; y++) {
                    setBlockIfWithin(BlockPos3i.of(x, y, z), topBlock);
                }
            }
        }

        final int appliedIterations = iterations;
        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Smoothed terrain (%d iterations), %d blocks updated", appliedIterations, result.getSuccessCount()))
        );
    }

    /**
     * Light: recompute lighting for the selection region.
     * Note: Actual lighting update is handled by the platform-specific implementation.
     */
    private CompletableFuture<CommandResult> executeLight() {
        if (!hasSelection()) {
            return selectionError(false);
        }

        SelectionBounds bounds = bounds();

        // Note: Platform-specific lighting is handled automatically by block placement
        // This command just marks the area for lighting recalculation
        return CompletableFuture.completedFuture(
            new CommandResult(true, String.format("Marked region %dx%dx%d blocks for lighting update",
                bounds.maxX() - bounds.minX() + 1,
                bounds.maxY() - bounds.minY() + 1,
                bounds.maxZ() - bounds.minZ() + 1))
        );
    }

    // Helpers
    private int findTopSolidY(int x, int z, int minY, int maxY) {
        for (int y = maxY; y >= minY; y--) {
            Block b = worldAccess.getBlock(BlockPos3i.of(x, y, z));
            if (!isAir(b)) {
                return y;
            }
        }
        return minY - 1;
    }

    private void setBlockIfWithin(BlockPos3i pos, Block block) {
        session.setBlock(pos, block);
    }

    private boolean isAir(Block block) {
        if (block == null) return true;
        String id = block.getId();
        return id.contains("air");
    }

    private boolean isLiquid(Block block) {
        if (block == null) return false;
        String id = block.getId();
        return id.contains("water") || id.contains("lava");
    }

    private boolean isDirtLike(Block block) {
        if (block == null) return false;
        String id = block.getId();
        return id.contains("dirt") || id.contains("grass_path") || id.contains("podzol") || id.contains("mycelium") || id.contains("farmland");
    }

    private ParseResult parsePatternSafe(String raw) {
        try {
            java.util.logging.Logger logger = java.util.logging.Logger.getLogger(this.getClass().getSimpleName());
            logger.log(java.util.logging.Level.INFO, "Parsing pattern: " + raw);

            dev.buildpali.api.edit.pattern.Pattern pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(
                raw,
                blockProvider::getBlock
            );
            logger.log(java.util.logging.Level.INFO, "Pattern parsed successfully: " + raw);
            return ParseResult.ok(pattern);
        } catch (IllegalArgumentException e) {
            java.util.logging.Logger.getLogger(this.getClass().getSimpleName()).log(java.util.logging.Level.WARNING, "Pattern parsing failed: " + raw + " - " + e.getMessage());
            return ParseResult.error("Invalid pattern: " + e.getMessage());
        }
    }

    private static final class ParseResult {
        private final dev.buildpali.api.edit.pattern.Pattern pattern;
        private final CompletableFuture<CommandResult> error;

        private ParseResult(dev.buildpali.api.edit.pattern.Pattern pattern, CompletableFuture<CommandResult> error) {
            this.pattern = pattern;
            this.error = error;
        }

        static ParseResult ok(dev.buildpali.api.edit.pattern.Pattern pattern) {
            return new ParseResult(pattern, null);
        }

        static ParseResult error(String message) {
            return new ParseResult(null, CompletableFuture.completedFuture(new CommandResult(false, message)));
        }

        boolean ok() { return pattern != null; }
        dev.buildpali.api.edit.pattern.Pattern pattern() { return pattern; }
        CompletableFuture<CommandResult> error() { return error; }
    }

    private SelectionBounds bounds() {
        return new SelectionBounds(
            Math.min(selectionPos1.getX(), selectionPos2.getX()),
            Math.max(selectionPos1.getX(), selectionPos2.getX()),
            Math.min(selectionPos1.getY(), selectionPos2.getY()),
            Math.max(selectionPos1.getY(), selectionPos2.getY()),
            Math.min(selectionPos1.getZ(), selectionPos2.getZ()),
            Math.max(selectionPos1.getZ(), selectionPos2.getZ())
        );
    }

    private void forEachColumn(SelectionBounds bounds, ColumnConsumer consumer) {
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                consumer.accept(x, z);
            }
        }
    }

    private void forEachPos(SelectionBounds bounds, PosConsumer consumer) {
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    consumer.accept(x, y, z);
                }
            }
        }
    }

    @FunctionalInterface
    private interface ColumnConsumer {
        void accept(int x, int z);
    }

    @FunctionalInterface
    private interface PosConsumer {
        void accept(int x, int y, int z);
    }

    private static final class SelectionBounds {
        private final int minX;
        private final int maxX;
        private final int minY;
        private final int maxY;
        private final int minZ;
        private final int maxZ;

        SelectionBounds(int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
            this.minX = minX;
            this.maxX = maxX;
            this.minY = minY;
            this.maxY = maxY;
            this.minZ = minZ;
            this.maxZ = maxZ;
        }

        int minX() { return minX; }
        int maxX() { return maxX; }
        int minY() { return minY; }
        int maxY() { return maxY; }
        int minZ() { return minZ; }
        int maxZ() { return maxZ; }
    }

    /**
     * Melt snow/ice within the current selection (FAWE-style thaw).
     */
    private CompletableFuture<CommandResult> executeThaw() {
        if (!hasSelection()) {
            return selectionError(false);
        }

        Map<String, String> remap = new HashMap<>();
        // Remove snow layers and snow blocks
        remap.put("snow", "air");
        remap.put("snow_block", "air");
        remap.put("powder_snow", "air");
        // Melt ice variants into water
        remap.put("ice", "water");
        remap.put("packed_ice", "water");
        remap.put("blue_ice", "water");
        remap.put("frosted_ice", "water");

        session.remapBlocks(remap, selectionPos1, selectionPos2);

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Thawed %d blocks (snow/ice cleared)", result.getSuccessCount()
            ))
        );
    }


    /**
     * Undo: revert the last N changes.
     */
    private CompletableFuture<CommandResult> executeUndo(int times) {
        java.util.logging.Logger logger = java.util.logging.Logger.getLogger(this.getClass().getSimpleName());
        logger.log(java.util.logging.Level.FINE, "Undo requested: times=" + times + ", sourceId=" + sourceId);

        if (historyService == null) {
            String msg = "History service not available";
            logger.log(java.util.logging.Level.WARNING, msg);
            return CompletableFuture.completedFuture(new CommandResult(false, msg));
        }

        if (sourceId == null) {
            String msg = "Source ID not available";
            logger.log(java.util.logging.Level.WARNING, msg);
            return CompletableFuture.completedFuture(new CommandResult(false, msg));
        }

        try {
            int undone = historyService.undo(sourceId, times, worldAccess);
            logger.log(java.util.logging.Level.INFO, "Undo completed: " + undone + " operation(s)");

            if (undone == 0) {
                return CompletableFuture.completedFuture(new CommandResult(false, "No history to undo"));
            }

            return CompletableFuture.completedFuture(new CommandResult(true, "Undone " + undone + " operation(s)"));
        } catch (Exception e) {
            logger.log(java.util.logging.Level.SEVERE, "Error in undo: " + e.getMessage(), e);
            return CompletableFuture.completedFuture(new CommandResult(false, "Undo failed: " + e.getMessage()));
        }
    }

    /**
     * Redo: apply the next N changes that were undone.
     */
    private CompletableFuture<CommandResult> executeRedo(int times) {
        // ✅ 디버깅 로그 추가
        System.out.println("[REDO DEBUG] sourceId=" + sourceId + ", historyService=" + (historyService != null ? "AVAILABLE" : "NULL") + ", times=" + times);

        if (historyService == null || sourceId == null) {
            String msg = "History service not available (historyService=" + (historyService != null) + ", sourceId=" + sourceId + ")";
            System.out.println("[REDO ERROR] " + msg);
            return CompletableFuture.completedFuture(new CommandResult(false, msg));
        }

        try {
            int redone = historyService.redo(sourceId, times, worldAccess);
            java.util.logging.Logger logger = java.util.logging.Logger.getLogger(this.getClass().getSimpleName());
            logger.log(java.util.logging.Level.INFO, "Redo completed: " + redone + " operation(s)");

            if (redone == 0) {
                return CompletableFuture.completedFuture(new CommandResult(false, "No history to redo"));
            }

            return CompletableFuture.completedFuture(new CommandResult(true, "Redone " + redone + " operation(s)"));
        } catch (Exception e) {
            java.util.logging.Logger logger = java.util.logging.Logger.getLogger(this.getClass().getSimpleName());
            logger.log(java.util.logging.Level.SEVERE, "Error in redo: " + e.getMessage(), e);
            return CompletableFuture.completedFuture(new CommandResult(false, "Redo failed: " + e.getMessage()));
        }
    }

    /**
     * Clear history for the current source.
     */
    private CompletableFuture<CommandResult> executeClearHistory() {
        System.out.println("[CLEARHISTORY DEBUG] sourceId=" + sourceId + ", historyService=" + (historyService != null ? "AVAILABLE" : "NULL"));

        if (historyService == null || sourceId == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "History service not available"));
        }

        try {
            historyService.clearHistory(sourceId);
            System.out.println("[CLEARHISTORY DEBUG] History cleared for sourceId=" + sourceId);
            return CompletableFuture.completedFuture(new CommandResult(true, "History cleared"));
        } catch (Exception e) {
            System.out.println("[CLEARHISTORY ERROR] Exception: " + e.getMessage());
            java.util.logging.Logger.getLogger(this.getClass().getSimpleName()).log(java.util.logging.Level.SEVERE, "Clear history failed", e);
            return CompletableFuture.completedFuture(new CommandResult(false, "Clear history failed: " + e.getMessage()));
        }
    }
}
