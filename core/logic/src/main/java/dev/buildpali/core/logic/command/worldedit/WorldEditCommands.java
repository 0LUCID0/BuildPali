package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.logic.generator.tree.TreeShapeGenerator;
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
    // ── New commands ──
    private static final Pattern MOVE_PATTERN  = Pattern.compile("^move\\s+(\\d+)(?:\\s+(\\w+))?(?:\\s+(-s))?$");
    private static final Pattern STACK_PATTERN = Pattern.compile("^stack\\s+(\\d+)(?:\\s+(\\w+))?(?:\\s+(-s))?$");
    private static final Pattern COUNT_PATTERN = Pattern.compile("^count(?:\\s+([\\w:,%_.-]+))?$");
    private static final Pattern DISTR_PATTERN = Pattern.compile("^distr$");
    private static final Pattern DEFORM_PATTERN = Pattern.compile("^deform\\s+(.+)$");
    private static final Pattern MASK_PATTERN   = Pattern.compile("^mask(?:\\s+(.+))?$");
    private static final Pattern UNMASK_PATTERN = Pattern.compile("^unmask$");
    private static final Pattern GMASK_PATTERN  = Pattern.compile("^gmask(?:\\s+(.+))?$");
    private static final Pattern FLORA_PATTERN  = Pattern.compile("^flora(?:\\s+(\\d+))?$");
    // ── Gen commands ──
    private static final Pattern MAZE_PATTERN     = Pattern.compile("^maze\\s+(\\S+)\\s+(\\d+)(?:\\s+(\\d+))?(?:\\s+-a\\s+(\\w+))?$");
    private static final Pattern GENERATE_PATTERN = Pattern.compile("^generate\\s+(\\S+)\\s+(.+)$");
    private static final Pattern LAYERS_PATTERN   = Pattern.compile("^layers\\s+(.+)$");
    private static final Pattern NOISE_PATTERN    = Pattern.compile("^noise\\s+(\\w+)(?:\\s+([0-9.]+))?$");
    private static final Pattern ORE_PATTERN      = Pattern.compile("^ore\\s+(\\S+)\\s+(\\d+)(?:\\s+(\\d+))?$");
    private static final Pattern CAVES_PATTERN    = Pattern.compile("^caves(?:\\s+([0-9.]+))?$");
    private static final Pattern TREE_PATTERN     = Pattern.compile("^tree\\s+(\\w+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+)(?:\\s+(-?\\d+))?)?$");

    private final AsyncEditSession session;
    private final BlockProvider blockProvider;
    private final WorldAccess worldAccess;
    private dev.buildpali.api.history.HistoryService historyService;
    private final String sourceId;
    private BlockPos3i currentPosition;
    private BlockPos3i selectionPos1;
    private BlockPos3i selectionPos2;
    // Per-command mask state (set by platform layer before execute())
    private dev.buildpali.core.logic.edit.mask.Mask activeMask = null;
    private dev.buildpali.core.logic.edit.mask.Mask globalMask = null;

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

    /** Set per-operation mask (applied after each setBlockIfWithin call). */
    public void setActiveMask(dev.buildpali.core.logic.edit.mask.Mask mask) {
        this.activeMask = mask;
    }
    /** Set global mask (stacked on top of activeMask). */
    public void setGlobalMask(dev.buildpali.core.logic.edit.mask.Mask mask) {
        this.globalMask = mask;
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

            // ── move <count> [direction] [-s] ──
            Matcher moveMatcher = MOVE_PATTERN.matcher(cmd);
            if (moveMatcher.matches()) {
                int count = Integer.parseInt(moveMatcher.group(1));
                String dir = moveMatcher.group(2) != null ? moveMatcher.group(2) : "me";
                boolean moveSelection = moveMatcher.group(3) != null;
                return executeMove(count, dir, moveSelection);
            }

            // ── stack <count> [direction] [-s] ──
            Matcher stackMatcher = STACK_PATTERN.matcher(cmd);
            if (stackMatcher.matches()) {
                int count = Integer.parseInt(stackMatcher.group(1));
                String dir = stackMatcher.group(2) != null ? stackMatcher.group(2) : "me";
                boolean moveSelection = stackMatcher.group(3) != null;
                return executeStack(count, dir, moveSelection);
            }

            // ── count [block] ──
            Matcher countMatcher = COUNT_PATTERN.matcher(cmd);
            if (countMatcher.matches()) {
                String block = countMatcher.group(1);
                return executeCount(block);
            }

            // ── distr ──
            if (DISTR_PATTERN.matcher(cmd).matches()) {
                return executeDistr();
            }

            // ── deform <expression> ──
            Matcher deformMatcher = DEFORM_PATTERN.matcher(cmd);
            if (deformMatcher.matches()) {
                return executeDeform(deformMatcher.group(1).trim());
            }

            // ── mask [expression] ──
            Matcher maskMatcher = MASK_PATTERN.matcher(cmd);
            if (maskMatcher.matches()) {
                String expr = maskMatcher.group(1) != null ? maskMatcher.group(1).trim() : null;
                return executeMask(expr);
            }

            // ── unmask ──
            if (UNMASK_PATTERN.matcher(cmd).matches()) {
                return executeMask(null);
            }

            // ── gmask [expression] ──
            Matcher gmaskMatcher = GMASK_PATTERN.matcher(cmd);
            if (gmaskMatcher.matches()) {
                String expr = gmaskMatcher.group(1) != null ? gmaskMatcher.group(1).trim() : null;
                return executeGmask(expr);
            }

            // ── flora [density] ──
            Matcher floraMatcher = FLORA_PATTERN.matcher(cmd);
            if (floraMatcher.matches()) {
                int density = floraMatcher.group(1) != null ? Integer.parseInt(floraMatcher.group(1)) : 10;
                return executeFlora(density);
            }

            // ── maze <block> <roomSize> [wallThick] [-a algo] ──
            Matcher mazeMatcher = MAZE_PATTERN.matcher(cmd);
            if (mazeMatcher.matches()) {
                String block   = mazeMatcher.group(1);
                int roomSize   = Integer.parseInt(mazeMatcher.group(2));
                int wallThick  = mazeMatcher.group(3) != null ? Integer.parseInt(mazeMatcher.group(3)) : 1;
                String algo    = mazeMatcher.group(4) != null ? mazeMatcher.group(4) : "dfs";
                return executeMaze(block, roomSize, wallThick, algo);
            }

            // ── generate <pattern> <expression> ──
            Matcher generateMatcher = GENERATE_PATTERN.matcher(cmd);
            if (generateMatcher.matches()) {
                return executeGenerate(generateMatcher.group(1), generateMatcher.group(2).trim());
            }

            // ── layers <spec> ──
            Matcher layersMatcher = LAYERS_PATTERN.matcher(cmd);
            if (layersMatcher.matches()) {
                return executeLayers(layersMatcher.group(1).trim());
            }

            // ── noise <type> [scale] ──
            Matcher noiseMatcher = NOISE_PATTERN.matcher(cmd);
            if (noiseMatcher.matches()) {
                String type  = noiseMatcher.group(1);
                double scale = noiseMatcher.group(2) != null ? Double.parseDouble(noiseMatcher.group(2)) : 1.0;
                return executeNoise(type, scale);
            }

            // ── ore <block> <size> [count] ──
            Matcher oreMatcher = ORE_PATTERN.matcher(cmd);
            if (oreMatcher.matches()) {
                String block = oreMatcher.group(1);
                int size     = Integer.parseInt(oreMatcher.group(2));
                int count    = oreMatcher.group(3) != null ? Integer.parseInt(oreMatcher.group(3)) : 1;
                return executeOre(block, size, count);
            }

            // ── caves [density] ──
            Matcher cavesMatcher = CAVES_PATTERN.matcher(cmd);
            if (cavesMatcher.matches()) {
                double density = cavesMatcher.group(1) != null ? Double.parseDouble(cavesMatcher.group(1)) : 0.5;
                return executeCaves(density);
            }

            // ── tree <type> [x y z] [salt] ──
            Matcher treeMatcher = TREE_PATTERN.matcher(cmd);
            if (treeMatcher.matches()) {
                String treeType = treeMatcher.group(1);
                BlockPos3i pos = currentPosition;
                if (treeMatcher.group(2) != null) {
                    pos = BlockPos3i.of(
                            Integer.parseInt(treeMatcher.group(2)),
                            Integer.parseInt(treeMatcher.group(3)),
                            Integer.parseInt(treeMatcher.group(4)));
                }
                long salt = treeMatcher.group(5) != null
                        ? Long.parseLong(treeMatcher.group(5))
                        : 0L;
                return executeTree(treeType, pos, salt);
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

    // ==================== NEW COMMANDS ====================

    /** Parse direction string → [dx, dy, dz]. Returns null for unknown direction. */
    private static int[] directionVector(String dir) {
        if (dir == null) dir = "south";
        switch (dir.toLowerCase()) {
            case "north": case "n": return new int[]{0, 0, -1};
            case "south": case "s": return new int[]{0, 0, 1};
            case "east":  case "e": return new int[]{1, 0, 0};
            case "west":  case "w": return new int[]{-1, 0, 0};
            case "up":    case "u": return new int[]{0, 1, 0};
            case "down":  case "d": return new int[]{0, -1, 0};
            default: return null;
        }
    }

    /**
     * move <count> [direction] [-s]
     * Moves all blocks in selection by count*direction.
     */
    private CompletableFuture<CommandResult> executeMove(int count, String direction, boolean moveSelection) {
        if (!hasSelection()) return selectionError(false);
        int[] dv = directionVector(direction);
        if (dv == null) return CompletableFuture.completedFuture(
                new CommandResult(false, "Unknown direction: " + direction + ". Use north/south/east/west/up/down"));

        SelectionBounds bounds = bounds();
        int dx = dv[0] * count, dy = dv[1] * count, dz = dv[2] * count;
        int sizeX = bounds.maxX() - bounds.minX() + 1;
        int sizeY = bounds.maxY() - bounds.minY() + 1;
        int sizeZ = bounds.maxZ() - bounds.minZ() + 1;

        // 1. Snapshot
        Block[][][] snap = new Block[sizeX][sizeY][sizeZ];
        for (int x = bounds.minX(); x <= bounds.maxX(); x++)
            for (int y = bounds.minY(); y <= bounds.maxY(); y++)
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++)
                    snap[x-bounds.minX()][y-bounds.minY()][z-bounds.minZ()] =
                            worldAccess.getBlock(BlockPos3i.of(x, y, z));

        Block air = blockProvider.getBlock("minecraft:air");
        // 2. Clear source
        for (int x = bounds.minX(); x <= bounds.maxX(); x++)
            for (int y = bounds.minY(); y <= bounds.maxY(); y++)
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++)
                    if (air != null) session.setBlock(BlockPos3i.of(x, y, z), air);

        // 3. Place at destination
        int placed = 0;
        for (int x = bounds.minX(); x <= bounds.maxX(); x++)
            for (int y = bounds.minY(); y <= bounds.maxY(); y++)
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    Block b = snap[x-bounds.minX()][y-bounds.minY()][z-bounds.minZ()];
                    if (b != null) {
                        session.setBlock(BlockPos3i.of(x+dx, y+dy, z+dz), b);
                        placed++;
                    }
                }

        final int movedCount = placed;
        // Compute new selection for -s flag
        final int[] np1 = moveSelection ? new int[]{selectionPos1.getX()+dx, selectionPos1.getY()+dy, selectionPos1.getZ()+dz} : null;
        final int[] np2 = moveSelection ? new int[]{selectionPos2.getX()+dx, selectionPos2.getY()+dy, selectionPos2.getZ()+dz} : null;

        return session.commit().thenApply(result -> new CommandResult(
                true,
                String.format("Moved %d blocks by (%d,%d,%d)", movedCount, dx, dy, dz),
                np1, np2));
    }

    /**
     * stack <count> [direction] [-s]
     * Stacks selection N times in direction (each copy = 1 selection-width offset).
     */
    private CompletableFuture<CommandResult> executeStack(int count, String direction, boolean moveSelection) {
        if (!hasSelection()) return selectionError(false);
        int[] dv = directionVector(direction);
        if (dv == null) return CompletableFuture.completedFuture(
                new CommandResult(false, "Unknown direction: " + direction));

        SelectionBounds bounds = bounds();
        int sizeX = bounds.maxX() - bounds.minX() + 1;
        int sizeY = bounds.maxY() - bounds.minY() + 1;
        int sizeZ = bounds.maxZ() - bounds.minZ() + 1;

        // Step size: selection extent in the direction
        int stepX = dv[0] != 0 ? sizeX * dv[0] : 0;
        int stepY = dv[1] != 0 ? sizeY * dv[1] : 0;
        int stepZ = dv[2] != 0 ? sizeZ * dv[2] : 0;

        // Snapshot
        Block[][][] snap = new Block[sizeX][sizeY][sizeZ];
        for (int x = bounds.minX(); x <= bounds.maxX(); x++)
            for (int y = bounds.minY(); y <= bounds.maxY(); y++)
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++)
                    snap[x-bounds.minX()][y-bounds.minY()][z-bounds.minZ()] =
                            worldAccess.getBlock(BlockPos3i.of(x, y, z));

        int placed = 0;
        for (int i = 1; i <= count; i++) {
            int ox = stepX * i, oy = stepY * i, oz = stepZ * i;
            for (int x = bounds.minX(); x <= bounds.maxX(); x++)
                for (int y = bounds.minY(); y <= bounds.maxY(); y++)
                    for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                        Block b = snap[x-bounds.minX()][y-bounds.minY()][z-bounds.minZ()];
                        if (b != null) {
                            session.setBlock(BlockPos3i.of(x+ox, y+oy, z+oz), b);
                            placed++;
                        }
                    }
        }

        final int total = placed;
        final int lastOX = stepX * count, lastOY = stepY * count, lastOZ = stepZ * count;
        final int[] np1 = moveSelection ? new int[]{selectionPos1.getX()+lastOX, selectionPos1.getY()+lastOY, selectionPos1.getZ()+lastOZ} : null;
        final int[] np2 = moveSelection ? new int[]{selectionPos2.getX()+lastOX, selectionPos2.getY()+lastOY, selectionPos2.getZ()+lastOZ} : null;

        return session.commit().thenApply(result -> new CommandResult(
                true,
                String.format("Stacked x%d (%d blocks total)", count, total),
                np1, np2));
    }

    /**
     * count [block] — count blocks in selection (optionally filtered by block type).
     */
    private CompletableFuture<CommandResult> executeCount(String blockFilter) {
        if (!hasSelection()) return selectionError(false);
        SelectionBounds bounds = bounds();
        int total = 0, matched = 0;

        for (int x = bounds.minX(); x <= bounds.maxX(); x++)
            for (int y = bounds.minY(); y <= bounds.maxY(); y++)
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    total++;
                    if (blockFilter == null) {
                        Block b = worldAccess.getBlock(BlockPos3i.of(x, y, z));
                        if (b != null && !isAir(b)) matched++;
                    } else {
                        Block b = worldAccess.getBlock(BlockPos3i.of(x, y, z));
                        if (b != null) {
                            String id = b.getId();
                            if (id.equals(blockFilter) || id.endsWith(":" + blockFilter)) matched++;
                        }
                    }
                }

        final int finalTotal = total, finalMatched = matched;
        String msg = blockFilter == null
                ? String.format("Non-air blocks: %d / %d (%.1f%%)", finalMatched, finalTotal, 100.0*finalMatched/Math.max(1,finalTotal))
                : String.format("'%s' count: %d / %d (%.1f%%)", blockFilter, finalMatched, finalTotal, 100.0*finalMatched/Math.max(1,finalTotal));
        return CompletableFuture.completedFuture(new CommandResult(true, msg));
    }

    /**
     * distr — block distribution statistics for the selection.
     */
    private CompletableFuture<CommandResult> executeDistr() {
        if (!hasSelection()) return selectionError(false);
        SelectionBounds bounds = bounds();
        java.util.Map<String, Integer> counts = new java.util.TreeMap<>();
        int total = 0;

        for (int x = bounds.minX(); x <= bounds.maxX(); x++)
            for (int y = bounds.minY(); y <= bounds.maxY(); y++)
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    Block b = worldAccess.getBlock(BlockPos3i.of(x, y, z));
                    String id = (b != null) ? b.getId() : "minecraft:air";
                    counts.merge(id, 1, Integer::sum);
                    total++;
                }

        // Sort by count descending, top 10
        java.util.List<java.util.Map.Entry<String, Integer>> sorted = new java.util.ArrayList<>(counts.entrySet());
        sorted.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Distribution (%d total):\n", total));
        int shown = Math.min(10, sorted.size());
        for (int i = 0; i < shown; i++) {
            java.util.Map.Entry<String, Integer> e = sorted.get(i);
            sb.append(String.format("  %s: %d (%.1f%%)\n", e.getKey(), e.getValue(), 100.0*e.getValue()/total));
        }
        if (sorted.size() > 10) sb.append("  ... (showing top 10)");
        return CompletableFuture.completedFuture(new CommandResult(true, sb.toString().trim()));
    }

    /**
     * deform <expression> — expression-based shape filter.
     * Blocks at relative pos (rx, ry, rz) where expr != 0 are kept; others become air.
     * Examples: "y < sin(x/5)*3+10", "x^2+z^2 < 100", "abs(x)+abs(z) < 10"
     */
    private CompletableFuture<CommandResult> executeDeform(String expression) {
        if (!hasSelection()) return selectionError(false);
        SelectionBounds bounds = bounds();
        double cx = (bounds.minX() + bounds.maxX()) / 2.0;
        double cy = (bounds.minY() + bounds.maxY()) / 2.0;
        double cz = (bounds.minZ() + bounds.maxZ()) / 2.0;

        dev.buildpali.core.logic.expression.ExpressionParser parser;
        try {
            parser = new dev.buildpali.core.logic.expression.ExpressionParser(expression);
        } catch (Exception e) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Invalid expression: " + e.getMessage()));
        }

        Block air = blockProvider.getBlock("minecraft:air");
        int affected = 0;
        for (int x = bounds.minX(); x <= bounds.maxX(); x++)
            for (int y = bounds.minY(); y <= bounds.maxY(); y++)
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    double rx = x - cx, ry = y - cy, rz = z - cz;
                    boolean keep;
                    try {
                        keep = parser.evaluateBoolean(rx, ry, rz);
                    } catch (Exception e) {
                        keep = false;
                    }
                    if (!keep && air != null) {
                        Block cur = worldAccess.getBlock(BlockPos3i.of(x, y, z));
                        if (cur != null && !isAir(cur)) {
                            setBlockIfWithin(BlockPos3i.of(x, y, z), air);
                            affected++;
                        }
                    }
                }

        final int count = affected;
        return session.commit().thenApply(r ->
                new CommandResult(true, String.format("Deform: removed %d blocks using expression '%s'", count, expression)));
    }

    /**
     * mask [expression] — set per-operation mask (stored as activation state; returned in result).
     * The platform layer reads activeMaskExpr from result metadata if needed.
     */
    private CompletableFuture<CommandResult> executeMask(String expression) {
        boolean clearing = expression == null || expression.isEmpty() || expression.equalsIgnoreCase("none");
        if (clearing) {
            this.activeMask = null;
            return CompletableFuture.completedFuture(new CommandResult(true, "Mask cleared"));
        }
        try {
            this.activeMask = dev.buildpali.core.logic.edit.mask.MaskParser.parse(expression);
            return CompletableFuture.completedFuture(new CommandResult(true, "Mask set: " + expression));
        } catch (Exception e) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Invalid mask expression: " + e.getMessage()));
        }
    }

    /**
     * gmask [expression] — set global mask (applies on top of active mask).
     */
    private CompletableFuture<CommandResult> executeGmask(String expression) {
        boolean clearing = expression == null || expression.isEmpty() || expression.equalsIgnoreCase("none");
        if (clearing) {
            this.globalMask = null;
            return CompletableFuture.completedFuture(new CommandResult(true, "Global mask cleared"));
        }
        try {
            this.globalMask = dev.buildpali.core.logic.edit.mask.MaskParser.parse(expression);
            return CompletableFuture.completedFuture(new CommandResult(true, "Global mask set: " + expression));
        } catch (Exception e) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Invalid global mask expression: " + e.getMessage()));
        }
    }

    /**
     * flora [density] — scatter vegetation on top surface of selection.
     * density: 1-100 (chance per column, default 10%).
     */
    private CompletableFuture<CommandResult> executeFlora(int density) {
        if (!hasSelection()) return selectionError(false);
        SelectionBounds bounds = bounds();
        double chance = Math.max(1, Math.min(100, density)) / 100.0;

        // Flora blocks: tall_grass, dandelion, poppy, blue_orchid, allium, azure_bluet,
        // red_tulip, orange_tulip, white_tulip, pink_tulip, oxeye_daisy, cornflower, lily_of_the_valley
        String[] floraIds = {
            "minecraft:short_grass", "minecraft:tall_grass",
            "minecraft:dandelion", "minecraft:poppy", "minecraft:blue_orchid",
            "minecraft:allium", "minecraft:azure_bluet", "minecraft:oxeye_daisy",
            "minecraft:cornflower", "minecraft:orange_tulip", "minecraft:pink_tulip"
        };
        // Resolve available flora blocks
        java.util.List<Block> floraBlocks = new java.util.ArrayList<>();
        for (String id : floraIds) {
            Block b = blockProvider.getBlock(id);
            if (b == null) b = blockProvider.getBlock(id.replace("minecraft:", ""));
            if (b != null) floraBlocks.add(b);
        }
        if (floraBlocks.isEmpty()) {
            Block grass = blockProvider.getBlock("minecraft:short_grass");
            if (grass == null) grass = blockProvider.getBlock("short_grass");
            if (grass == null) grass = blockProvider.getBlock("minecraft:tall_grass");
            if (grass != null) floraBlocks.add(grass);
        }
        if (floraBlocks.isEmpty()) {
            return CompletableFuture.completedFuture(new CommandResult(false, "No flora blocks available"));
        }

        java.util.Random rng = new java.util.Random();
        int placed = 0;
        for (int x = bounds.minX(); x <= bounds.maxX(); x++)
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                if (rng.nextDouble() > chance) continue;
                int topY = findTopSolidY(x, z, bounds.minY(), bounds.maxY());
                int placeY = topY + 1;
                if (topY < bounds.minY() || placeY > bounds.maxY() + 1) continue;
                Block above = worldAccess.getBlock(BlockPos3i.of(x, placeY, z));
                if (!isAir(above)) continue;
                Block flora = floraBlocks.get(rng.nextInt(floraBlocks.size()));
                setBlockIfWithin(BlockPos3i.of(x, placeY, z), flora);
                placed++;
            }

        final int total = placed;
        return session.commit().thenApply(r ->
                new CommandResult(true, String.format("Flora: placed %d plants (density=%d%%)", total, density)));
    }

    // ==================== GEN COMMANDS ====================

    /**
     * maze <block> <roomSize> <wallThick> [-a algo]
     * Generates a maze within the selection using UltimateMazeGenerator.
     */
    private CompletableFuture<CommandResult> executeMaze(String blockId, int roomSize, int wallThick, String algo) {
        if (!hasSelection()) return selectionError(false);
        Block wallBlock = blockProvider.getBlock("minecraft:" + blockId);
        if (wallBlock == null) wallBlock = blockProvider.getBlock(blockId);
        if (wallBlock == null)
            return CompletableFuture.completedFuture(new CommandResult(false, "Unknown block: " + blockId));
        final Block wBlock = wallBlock;

        Block air = blockProvider.getBlock("minecraft:air");
        SelectionBounds bounds = bounds();

        // First clear the selection with air
        if (air != null) {
            for (int x = bounds.minX(); x <= bounds.maxX(); x++)
                for (int y = bounds.minY(); y <= bounds.maxY(); y++)
                    for (int z = bounds.minZ(); z <= bounds.maxZ(); z++)
                        session.setBlock(BlockPos3i.of(x, y, z), air);
        }

        // Generate maze
        dev.buildpali.core.logic.shape.maze.UltimateMazeGenerator gen =
                new dev.buildpali.core.logic.shape.maze.UltimateMazeGenerator();
        dev.buildpali.core.logic.shape.maze.MazeAlgorithm.MazeResult result =
                gen.generate(bounds.minX(), bounds.minY(), bounds.minZ(),
                        bounds.maxX(), bounds.maxY(), bounds.maxZ(),
                        String.valueOf(roomSize), wallThick, algo, 0L);

        // Place wall blocks
        int placed = 0;
        if (result.getWallPositions() != null) {
            for (BlockPos3i pos : result.getWallPositions()) {
                setBlockIfWithin(pos, wBlock);
                placed++;
            }
        }
        final int wallCount = placed;
        final int roomCount = result.getRoomCount();
        return session.commit().thenApply(r ->
                new CommandResult(true, String.format(
                        "Maze generated: %d wall blocks, %d rooms (algo=%s)", wallCount, roomCount, algo)));
    }

    /**
     * generate <pattern> <expression>
     * Places blocks where expression(x,y,z) != 0 (relative to selection center).
     * Example: /bp gen generate stone x^2+y^2+z^2<100
     */
    private CompletableFuture<CommandResult> executeGenerate(String patternStr, String expression) {
        if (!hasSelection()) return selectionError(false);

        dev.buildpali.api.edit.pattern.Pattern pattern;
        try {
            pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(patternStr, blockProvider::getBlock);
        } catch (Exception e) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Invalid pattern: " + e.getMessage()));
        }

        dev.buildpali.core.logic.expression.ExpressionParser parser;
        try {
            parser = new dev.buildpali.core.logic.expression.ExpressionParser(expression);
        } catch (Exception e) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Invalid expression: " + e.getMessage()));
        }

        SelectionBounds bounds = bounds();
        double cx = (bounds.minX() + bounds.maxX()) / 2.0;
        double cy = (bounds.minY() + bounds.maxY()) / 2.0;
        double cz = (bounds.minZ() + bounds.maxZ()) / 2.0;
        int placed = 0;

        for (int x = bounds.minX(); x <= bounds.maxX(); x++)
            for (int y = bounds.minY(); y <= bounds.maxY(); y++)
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    try {
                        if (parser.evaluateBoolean(x - cx, y - cy, z - cz)) {
                            session.setBlockWithPattern(BlockPos3i.of(x, y, z), pattern);
                            placed++;
                        }
                    } catch (Exception ignored) {}
                }

        final int count = placed;
        return session.commit().thenApply(r ->
                new CommandResult(true, String.format("Generated %d blocks using '%s'", count, expression)));
    }

    /**
     * layers <spec>
     * Fills selection with vertical layers.
     * Spec format: y=start-end:block,y=start-end:block,...
     * Example: y=0-10:stone,y=11-20:dirt,y=21-50:grass_block
     */
    private CompletableFuture<CommandResult> executeLayers(String spec) {
        if (!hasSelection()) return selectionError(false);
        // Parse layer specs
        java.util.List<int[]> ranges = new java.util.ArrayList<>();   // [minY, maxY]
        java.util.List<dev.buildpali.api.edit.pattern.Pattern> patterns = new java.util.ArrayList<>();

        for (String part : spec.split(",")) {
            part = part.trim();
            // Expect: y=start-end:block  OR just start-end:block
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                    "(?:y\\s*=\\s*)?(\\d+)-(\\d+)\\s*:\\s*(.+)").matcher(part);
            if (!m.matches()) {
                return CompletableFuture.completedFuture(
                        new CommandResult(false, "Invalid layer spec: '" + part + "'. Expected y=start-end:block"));
            }
            int lo = Integer.parseInt(m.group(1));
            int hi = Integer.parseInt(m.group(2));
            String blockStr = m.group(3).trim();
            try {
                dev.buildpali.api.edit.pattern.Pattern p =
                        dev.buildpali.core.logic.edit.pattern.PatternParser.parse(blockStr, blockProvider::getBlock);
                ranges.add(new int[]{lo, hi});
                patterns.add(p);
            } catch (Exception e) {
                return CompletableFuture.completedFuture(new CommandResult(false, "Invalid block '" + blockStr + "': " + e.getMessage()));
            }
        }

        SelectionBounds bounds = bounds();
        int placed = 0;
        for (int x = bounds.minX(); x <= bounds.maxX(); x++)
            for (int y = bounds.minY(); y <= bounds.maxY(); y++)
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    for (int i = 0; i < ranges.size(); i++) {
                        int lo = ranges.get(i)[0], hi = ranges.get(i)[1];
                        if (y >= lo && y <= hi) {
                            session.setBlockWithPattern(BlockPos3i.of(x, y, z), patterns.get(i));
                            placed++;
                            break;
                        }
                    }
                }

        final int count = placed;
        return session.commit().thenApply(r ->
                new CommandResult(true, String.format("Layers applied: %d blocks", count)));
    }

    /**
     * noise <type> <scale>
     * Applies noise-based terrain deformation to the selection surface.
     * Types: perlin, simplex, ridged, billow, voronoi, cellular, value
     */
    private CompletableFuture<CommandResult> executeNoise(String type, double scale) {
        if (!hasSelection()) return selectionError(false);
        SelectionBounds bounds = bounds();
        long seed = System.currentTimeMillis();
        int modified = 0;

        // Determine noise amplitude (half the selection height)
        int amplitude = Math.max(1, (bounds.maxY() - bounds.minY()) / 4);

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                double nx = x * scale * 0.1;
                double nz = z * scale * 0.1;
                double raw = sampleNoise(type, nx, nz, seed);      // [-1, 1]
                int delta = (int)(raw * amplitude);
                int currentTop = findTopSolidY(x, z, bounds.minY(), bounds.maxY());
                if (currentTop < bounds.minY()) continue;

                Block topBlock = worldAccess.getBlock(BlockPos3i.of(x, currentTop, z));
                if (topBlock == null) continue;

                int newTop = Math.min(bounds.maxY(), Math.max(bounds.minY(), currentTop + delta));
                if (newTop == currentTop) continue;

                Block air = blockProvider.getBlock("minecraft:air");
                if (newTop < currentTop) {
                    // Remove blocks from newTop+1 to currentTop
                    for (int y = newTop + 1; y <= currentTop; y++)
                        if (air != null) setBlockIfWithin(BlockPos3i.of(x, y, z), air);
                } else {
                    // Add blocks from currentTop+1 to newTop
                    for (int y = currentTop + 1; y <= newTop; y++)
                        setBlockIfWithin(BlockPos3i.of(x, y, z), topBlock);
                }
                modified++;
            }
        }

        final int count = modified;
        final String typeFinal = type;
        return session.commit().thenApply(r ->
                new CommandResult(true, String.format("Noise '%s' applied to %d columns", typeFinal, count)));
    }

    /**
     * ore <block> <size> <count>
     * Scatters <count> ore veins of <size> blocks within the selection.
     */
    private CompletableFuture<CommandResult> executeOre(String blockId, int size, int count) {
        if (!hasSelection()) return selectionError(false);
        Block ore = blockProvider.getBlock("minecraft:" + blockId);
        if (ore == null) ore = blockProvider.getBlock(blockId);
        if (ore == null)
            return CompletableFuture.completedFuture(new CommandResult(false, "Unknown block: " + blockId));
        final Block oreBlock = ore;
        SelectionBounds bounds = bounds();
        java.util.Random rng = new java.util.Random();
        int sizeX = bounds.maxX() - bounds.minX(), sizeY = bounds.maxY() - bounds.minY(), sizeZ = bounds.maxZ() - bounds.minZ();
        if (sizeX < 1 || sizeY < 1 || sizeZ < 1)
            return CompletableFuture.completedFuture(new CommandResult(false, "Selection too small for ore generation"));

        int placed = 0;
        for (int v = 0; v < count; v++) {
            // Random vein origin within selection
            int ox = bounds.minX() + rng.nextInt(sizeX + 1);
            int oy = bounds.minY() + rng.nextInt(sizeY + 1);
            int oz = bounds.minZ() + rng.nextInt(sizeZ + 1);
            // Place roughly spherical vein
            int r = Math.max(1, size / 2);
            for (int dx = -r; dx <= r; dx++)
                for (int dy = -r; dy <= r; dy++)
                    for (int dz = -r; dz <= r; dz++) {
                        if (dx*dx + dy*dy + dz*dz > r*r) continue;
                        if (rng.nextDouble() > 0.7) continue; // random sparseness
                        BlockPos3i pos = BlockPos3i.of(ox+dx, oy+dy, oz+dz);
                        if (ox+dx >= bounds.minX() && ox+dx <= bounds.maxX() &&
                            oy+dy >= bounds.minY() && oy+dy <= bounds.maxY() &&
                            oz+dz >= bounds.minZ() && oz+dz <= bounds.maxZ()) {
                            Block cur = worldAccess.getBlock(pos);
                            if (cur != null && !isAir(cur)) {
                                setBlockIfWithin(pos, oreBlock);
                                placed++;
                            }
                        }
                    }
        }
        final int total = placed;
        return session.commit().thenApply(r ->
                new CommandResult(true, String.format("Ore '%s': placed %d blocks in %d veins", blockId, total, count)));
    }

    /**
     * caves <density>
     * Carves caves through the selection using 3D noise.
     * density: 0.1 (few) ~ 1.0 (many caves)
     */
    private CompletableFuture<CommandResult> executeCaves(double density) {
        if (!hasSelection()) return selectionError(false);
        SelectionBounds bounds = bounds();
        Block air = blockProvider.getBlock("minecraft:air");
        if (air == null) return CompletableFuture.completedFuture(new CommandResult(false, "Air block not found"));

        long seed = System.currentTimeMillis();
        double threshold = 1.0 - density;  // high density → low threshold → more air
        double freq = 0.08;
        int carved = 0;

        for (int x = bounds.minX(); x <= bounds.maxX(); x++)
            for (int y = bounds.minY(); y <= bounds.maxY(); y++)
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    double n1 = sampleNoise3D(x * freq, y * freq * 1.5, z * freq, seed);
                    double n2 = sampleNoise3D(x * freq + 100, y * freq * 1.5 + 50, z * freq + 200, seed + 1);
                    double combined = Math.abs(n1) + Math.abs(n2);
                    if (combined < threshold * 0.8) {
                        Block cur = worldAccess.getBlock(BlockPos3i.of(x, y, z));
                        if (cur != null && !isAir(cur)) {
                            setBlockIfWithin(BlockPos3i.of(x, y, z), air);
                            carved++;
                        }
                    }
                }

        final int count = carved;
        return session.commit().thenApply(r ->
                new CommandResult(true, String.format("Caves carved: %d blocks removed (density=%.1f)", count, density)));
    }

    /**
     * tree <type> [x y z]
     * Places a procedural tree at the given position.
     * Types: oak, birch, spruce, jungle, acacia, dark_oak, cherry, bamboo, generic
     */
    private CompletableFuture<CommandResult> executeTree(String type, BlockPos3i base) {
        return executeTree(type, base, 0L);
    }

    /**
     * Tree placement with salt for re-roll variation.
     * salt=0 → 위치+타입 기반 결정적. salt≠0 → 재추첨된 결과.
     * 클라이언트 프리뷰가 같은 salt 를 사용하면 실제 결과와 완전 일치.
     */
    private CompletableFuture<CommandResult> executeTree(String type, BlockPos3i base, long salt) {
        String logId, leafId;
        int height;
        switch (type.toLowerCase()) {
            case "birch":
                logId = "minecraft:birch_log"; leafId = "minecraft:birch_leaves"; height = 6; break;
            case "spruce":
                logId = "minecraft:spruce_log"; leafId = "minecraft:spruce_leaves"; height = 9; break;
            case "jungle":
                logId = "minecraft:jungle_log"; leafId = "minecraft:jungle_leaves"; height = 12; break;
            case "acacia":
                logId = "minecraft:acacia_log"; leafId = "minecraft:acacia_leaves"; height = 5; break;
            case "dark_oak":
                logId = "minecraft:dark_oak_log"; leafId = "minecraft:dark_oak_leaves"; height = 6; break;
            case "cherry":
                logId = "minecraft:cherry_log"; leafId = "minecraft:cherry_leaves"; height = 5; break;
            case "bamboo":
                return executeBamboo(base, 8 + new java.util.Random().nextInt(6));
            default: // oak, generic
                logId = "minecraft:oak_log"; leafId = "minecraft:oak_leaves"; height = 5;
        }

        Block log  = resolveBlock(logId);
        Block leaf = resolveBlock(leafId);
        if (log == null || leaf == null)
            return CompletableFuture.completedFuture(new CommandResult(false, "Missing blocks for tree type: " + type));

        placeTree(type.toLowerCase(), base, height, log, leaf, salt);

        final String t = type;
        return session.commit().thenApply(r ->
                new CommandResult(true, "Tree '" + t + "' placed at " + base.getX() + "," + base.getY() + "," + base.getZ()));
    }

    /** Dispatch to shared TreeShapeGenerator (single source of truth with client preview). */
    private void placeTree(String type, BlockPos3i base, int height, Block log, Block leaf, long salt) {
        int bx = base.getX(), by = base.getY(), bz = base.getZ();
        // 기존 하드코딩 알고리즘 대신 공유 TreeShapeGenerator 사용.
        // salt 는 재추첨 값. 같은 (x,y,z,type,salt) → 같은 결과 (수학적 보장).
        TreeShapeGenerator.Type t = TreeShapeGenerator.Type.from(type);
        TreeShapeGenerator.Shape shape = TreeShapeGenerator.generate(t, bx, by, bz, salt);
        for (int[] p : shape.trunk) {
            setBlockIfWithin(BlockPos3i.of(p[0], p[1], p[2]), log);
        }
        for (int[] p : shape.leaves) {
            setBlockIfWithin(BlockPos3i.of(p[0], p[1], p[2]), leaf);
        }
    }

    // ────────────────────────────────────────────────────────────────────
    // Legacy per-type tree builders kept as reference (unused since Phase D
    // switched to TreeShapeGenerator). Do not delete — useful for regression
    // testing and to compare against future vanilla-inspired variants.
    // ────────────────────────────────────────────────────────────────────

    /** Oak: rounded canopy. @deprecated Use TreeShapeGenerator instead. */
    @SuppressWarnings("unused")
    @Deprecated
    private void placeOakTree(int bx, int by, int bz, int h, Block log, Block leaf) {
        for (int y = 0; y < h; y++) setBlockIfWithin(BlockPos3i.of(bx, by+y, bz), log);
        int top = by + h;
        for (int[] ld : new int[][]{{2,0},{2,1},{1,2},{0,2}}) {
            int r = ld[0], dy = ld[1];
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    if (dx*dx+dz*dz <= r*r+1)
                        setBlockIfWithin(BlockPos3i.of(bx+dx, top+dy-1, bz+dz), leaf);
        }
    }

    /** Birch / generic thin tree: narrow canopy. @deprecated Use TreeShapeGenerator instead. */
    @SuppressWarnings("unused")
    @Deprecated
    private void placeThinTree(int bx, int by, int bz, int h, Block log, Block leaf, int canopyR) {
        for (int y = 0; y < h; y++) setBlockIfWithin(BlockPos3i.of(bx, by+y, bz), log);
        int top = by + h;
        for (int dy = -1; dy <= 1; dy++) {
            int r = (dy == 0) ? canopyR : canopyR - 1;
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    if (dx*dx+dz*dz <= r*r+1)
                        setBlockIfWithin(BlockPos3i.of(bx+dx, top+dy, bz+dz), leaf);
        }
    }

    /** Spruce: conical layered canopy. @deprecated Use TreeShapeGenerator instead. */
    @SuppressWarnings("unused")
    @Deprecated
    private void placeSpruceTree(int bx, int by, int bz, int h, Block log, Block leaf) {
        for (int y = 0; y < h; y++) setBlockIfWithin(BlockPos3i.of(bx, by+y, bz), log);
        int top = by + h;
        // Layers from top down, increasing radius
        int[] radii = {0, 1, 2, 2, 1, 2, 3}; // per layer offset from top
        for (int i = 0; i < radii.length && i <= h; i++) {
            int r = radii[i];
            int ly = top - i;
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    if (dx*dx+dz*dz <= r*r+1)
                        setBlockIfWithin(BlockPos3i.of(bx+dx, ly, bz+dz), leaf);
        }
    }

    /** Jungle: tall trunk, large spherical canopy. @deprecated Use TreeShapeGenerator instead. */
    @SuppressWarnings("unused")
    @Deprecated
    private void placeJungleTree(int bx, int by, int bz, int h, Block log, Block leaf) {
        // 2x2 trunk
        for (int y = 0; y < h; y++) {
            setBlockIfWithin(BlockPos3i.of(bx, by+y, bz), log);
            setBlockIfWithin(BlockPos3i.of(bx+1, by+y, bz), log);
            setBlockIfWithin(BlockPos3i.of(bx, by+y, bz+1), log);
            setBlockIfWithin(BlockPos3i.of(bx+1, by+y, bz+1), log);
        }
        int top = by + h;
        int r = 4;
        for (int dx = -r; dx <= r; dx++)
            for (int dy = -2; dy <= 2; dy++)
                for (int dz = -r; dz <= r; dz++)
                    if (dx*dx+(dy*2)*(dy*2)+dz*dz <= r*r*2)
                        setBlockIfWithin(BlockPos3i.of(bx+dx, top+dy, bz+dz), leaf);
    }

    /** Acacia: forked trunk, flat canopy. @deprecated Use TreeShapeGenerator instead. */
    @SuppressWarnings("unused")
    @Deprecated
    private void placeAcaciaTree(int bx, int by, int bz, int h, Block log, Block leaf) {
        // Straight trunk then fork
        for (int y = 0; y < h-1; y++) setBlockIfWithin(BlockPos3i.of(bx, by+y, bz), log);
        // Fork at h-1
        int fy = by + h - 1;
        int[][] forks = {{1,0},{-1,0},{0,1},{0,-1}};
        for (int[] f : forks) {
            setBlockIfWithin(BlockPos3i.of(bx+f[0], fy, bz+f[1]), log);
            setBlockIfWithin(BlockPos3i.of(bx+f[0], fy+1, bz+f[1]), log);
            // Flat canopy over each fork
            int cx2 = bx+f[0]*2, cz2 = bz+f[1]*2;
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    setBlockIfWithin(BlockPos3i.of(cx2+dx, fy+2, cz2+dz), leaf);
        }
    }

    /** Dark oak: 2x2 trunk, mushroom-like flat canopy. @deprecated Use TreeShapeGenerator instead. */
    @SuppressWarnings("unused")
    @Deprecated
    private void placeDarkOakTree(int bx, int by, int bz, int h, Block log, Block leaf) {
        for (int y = 0; y < h; y++) {
            setBlockIfWithin(BlockPos3i.of(bx, by+y, bz), log);
            setBlockIfWithin(BlockPos3i.of(bx+1, by+y, bz), log);
            setBlockIfWithin(BlockPos3i.of(bx, by+y, bz+1), log);
            setBlockIfWithin(BlockPos3i.of(bx+1, by+y, bz+1), log);
        }
        int top = by + h;
        for (int dx = -3; dx <= 4; dx++)
            for (int dz = -3; dz <= 4; dz++)
                for (int dy = 0; dy <= 1; dy++)
                    if (Math.abs(dx) + Math.abs(dz) <= 5)
                        setBlockIfWithin(BlockPos3i.of(bx+dx, top+dy, bz+dz), leaf);
    }

    /** Bamboo: single thin culm, bamboo_block. */
    private CompletableFuture<CommandResult> executeBamboo(BlockPos3i base, int height) {
        Block bamboo = resolveBlock("minecraft:bamboo");
        if (bamboo == null) bamboo = resolveBlock("bamboo");
        if (bamboo == null) return CompletableFuture.completedFuture(new CommandResult(false, "bamboo block not found"));
        final Block b = bamboo;
        for (int y = 0; y < height; y++) session.setBlock(BlockPos3i.of(base.getX(), base.getY()+y, base.getZ()), b);
        return session.commit().thenApply(r ->
                new CommandResult(true, "Bamboo placed (" + height + " blocks)"));
    }

    /** Resolve block by id, with and without minecraft: prefix. */
    private Block resolveBlock(String id) {
        Block b = blockProvider.getBlock(id);
        if (b == null && !id.contains(":")) b = blockProvider.getBlock("minecraft:" + id);
        if (b == null &&  id.startsWith("minecraft:")) b = blockProvider.getBlock(id.substring(10));
        return b;
    }

    // ── Noise helpers (inline, no terrain module dependency) ──

    /** Sample 2D noise in [-1,1] for terrain surface deformation. */
    private static double sampleNoise(String type, double x, double z, long seed) {
        switch (type.toLowerCase()) {
            case "ridged":
                return 1.0 - 2.0 * Math.abs(valueNoise2D(x, z, seed));
            case "billow":
                return 2.0 * Math.abs(valueNoise2D(x, z, seed)) - 1.0;
            case "voronoi": case "cellular":
                return voronoiNoise2D(x, z, seed);
            default: // perlin, simplex, value, etc.
                return valueNoise2D(x, z, seed);
        }
    }

    /** Sample 3D noise in [-1,1] for cave carving. */
    private static double sampleNoise3D(double x, double y, double z, long seed) {
        // Multi-octave value noise
        double total = 0, amp = 1, freq = 1, maxAmp = 0;
        for (int i = 0; i < 3; i++) {
            total += valueNoise3D(x * freq, y * freq, z * freq, seed + i * 1000) * amp;
            maxAmp += amp; amp *= 0.5; freq *= 2.0;
        }
        return total / maxAmp;
    }

    /** Simple smooth 2D value noise via bilinear interpolation. */
    private static double valueNoise2D(double x, double z, long seed) {
        int xi = (int)Math.floor(x), zi = (int)Math.floor(z);
        double xf = x - xi, zf = z - zi;
        double u = fade(xf), v = fade(zf);
        double n00 = hash2D(xi,   zi,   seed);
        double n10 = hash2D(xi+1, zi,   seed);
        double n01 = hash2D(xi,   zi+1, seed);
        double n11 = hash2D(xi+1, zi+1, seed);
        return lerp(v, lerp(u, n00, n10), lerp(u, n01, n11));
    }

    /** Simple smooth 3D value noise via trilinear interpolation. */
    private static double valueNoise3D(double x, double y, double z, long seed) {
        int xi = (int)Math.floor(x), yi = (int)Math.floor(y), zi = (int)Math.floor(z);
        double xf = x - xi, yf = y - yi, zf = z - zi;
        double u = fade(xf), v = fade(yf), w = fade(zf);
        double n000 = hash3D(xi,   yi,   zi,   seed), n100 = hash3D(xi+1, yi,   zi,   seed);
        double n010 = hash3D(xi,   yi+1, zi,   seed), n110 = hash3D(xi+1, yi+1, zi,   seed);
        double n001 = hash3D(xi,   yi,   zi+1, seed), n101 = hash3D(xi+1, yi,   zi+1, seed);
        double n011 = hash3D(xi,   yi+1, zi+1, seed), n111 = hash3D(xi+1, yi+1, zi+1, seed);
        return lerp(w, lerp(v, lerp(u, n000, n100), lerp(u, n010, n110)),
                       lerp(v, lerp(u, n001, n101), lerp(u, n011, n111)));
    }

    /** Simple Voronoi noise — returns closest-cell distance mapped to [-1,1]. */
    private static double voronoiNoise2D(double x, double z, long seed) {
        int xi = (int)Math.floor(x), zi = (int)Math.floor(z);
        double minDist = Double.MAX_VALUE;
        for (int cx = xi - 1; cx <= xi + 1; cx++)
            for (int cz = zi - 1; cz <= zi + 1; cz++) {
                double px = cx + (hash2D(cx, cz, seed) * 0.5 + 0.5);
                double pz = cz + (hash2D(cx, cz, seed + 9973) * 0.5 + 0.5);
                double d = (x - px) * (x - px) + (z - pz) * (z - pz);
                if (d < minDist) minDist = d;
            }
        return Math.min(1.0, Math.sqrt(minDist)) * 2.0 - 1.0;
    }

    private static double hash2D(int x, int z, long seed) {
        long n = seed ^ (x * 374761393L) ^ (z * 668265263L);
        n = (n ^ (n >> 13)) * 1274126177L;
        return (double)((n ^ (n >> 16)) & 0xFFFFFFL) / 0x800000L - 1.0;
    }

    private static double hash3D(int x, int y, int z, long seed) {
        long n = seed ^ (x * 374761393L) ^ (y * 1013904223L) ^ (z * 668265263L);
        n = (n ^ (n >> 13)) * 1274126177L;
        return (double)((n ^ (n >> 16)) & 0xFFFFFFL) / 0x800000L - 1.0;
    }

    private static double fade(double t) { return t * t * t * (t * (t * 6 - 15) + 10); }
    private static double lerp(double t, double a, double b) { return a + t * (b - a); }

    // Helpers
    private int findTopSolidY(int x, int z, int minY, int maxY) {        for (int y = maxY; y >= minY; y--) {
            Block b = worldAccess.getBlock(BlockPos3i.of(x, y, z));
            if (!isAir(b)) {
                return y;
            }
        }
        return minY - 1;
    }

    private void setBlockIfWithin(BlockPos3i pos, Block block) {
        // Check active mask + global mask before placing
        if (activeMask != null || globalMask != null) {
            Block cur = worldAccess.getBlock(pos);
            String curId = cur != null ? cur.getId() : "minecraft:air";
            if (activeMask != null && !activeMask.test(pos, curId)) return;
            if (globalMask  != null && !globalMask.test(pos, curId)) return;
        }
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
