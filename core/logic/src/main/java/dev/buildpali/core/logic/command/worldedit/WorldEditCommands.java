package dev.buildpali.core.logic.command.worldedit;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import java.util.logging.Level;
import java.util.logging.Logger;


import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.api.io.WorldAccess;

import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.pattern.SessionPatternContext;

/**
 * BuildPali command parser and executor.
 * Supports commands like: /bp sphere stone 10, /bp cylinder glass 5 20
 * Note: This is NOT WorldEdit - only /bp commands are supported.
 */
public class WorldEditCommands {

    // ====================================================================
    // Legacy command patterns still in use by executeLegacyCommands()
    // ====================================================================
    private static final Pattern UNDO_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?undo(?:\\s+(\\d+))?$");
    private static final Pattern REDO_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?redo(?:\\s+(\\d+))?$");
    private static final Pattern CLEARHISTORY_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?clearhistory$");
    private static final Pattern MASK_PATTERN   = Pattern.compile("^mask(?:\\s+(.+))?$");
    private static final Pattern UNMASK_PATTERN = Pattern.compile("^unmask$");
    private static final Pattern GMASK_PATTERN  = Pattern.compile("^gmask(?:\\s+(.+))?$");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    private final AsyncEditSession session;
    private final BlockProvider blockProvider;
    private final WorldAccess worldAccess;
    private HistoryService historyService;
    private final String sourceId;
    private BlockPos3i currentPosition;
    private BlockPos3i selectionPos1;
    private BlockPos3i selectionPos2;
    
    // Per-command mask state (set by platform layer before execute())
    private Mask activeMask = null;
    private Mask globalMask = null;

    // Command pattern: registries for shape and selection commands
    private final ShapeCommandRegistry shapeCommandRegistry;
    private final SelectionCommandRegistry selectionCommandRegistry;

    public WorldEditCommands(AsyncEditSession session, BlockProvider blockProvider, WorldAccess worldAccess) {
        this(session, blockProvider, worldAccess, null, null);
    }

    public WorldEditCommands(AsyncEditSession session, BlockProvider blockProvider, WorldAccess worldAccess, String sourceId, HistoryService historyService) {
        this.session = session;
        this.blockProvider = blockProvider;
        this.worldAccess = worldAccess;
        this.currentPosition = BlockPos3i.ZERO;
        this.selectionPos1 = null;
        this.selectionPos2 = null;
        this.sourceId = sourceId;
        this.historyService = historyService;
        // patterns applied through the session see the block they replace and the player
        if (session != null && worldAccess != null) {
            session.setPatternEnvironment(worldAccess::getBlock,
                SessionPatternContext.of(worldAccess, sourceId));
        }

        // Initialize command registries
        this.shapeCommandRegistry = initializeShapeCommandRegistry();
        this.selectionCommandRegistry = initializeSelectionCommandRegistry();
    }

    /** Set per-operation mask (applied after each setBlockIfWithin call). */
    public void setActiveMask(Mask mask) {
        this.activeMask = mask;
    }
    /** Set global mask (stacked on top of activeMask). */
    public void setGlobalMask(Mask mask) {
        this.globalMask = mask;
    }

    /**
     * Initialize the shape command registry with all available commands.
     */
    private ShapeCommandRegistry initializeShapeCommandRegistry() {
        ShapeCommandRegistry registry = new ShapeCommandRegistry();

        // Basic shapes
        registry.register(new CuboidShapeCommand());
        registry.register(new SphereShapeCommand());
        registry.register(new BlobShapeCommand());
        registry.register(new CylinderShapeCommand());

        // Intermediate shapes
        registry.register(new PyramidShapeCommand());
        registry.register(new ConeShapeCommand());
        registry.register(new TorusShapeCommand());
        registry.register(new DomeShapeCommand());

        // Advanced shapes
        registry.register(new EllipsoidShapeCommand());
        registry.register(new CircleShapeCommand());

        // Procedural generation shapes
        registry.register(new TreeShapeCommand());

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

        // Migrated legacy/generation commands
        registry.register(new FillSelectionCommand());
        registry.register(new ThawSelectionCommand());
        registry.register(new NaturalizeSelectionCommand());
        registry.register(new OverlaySelectionCommand());
        registry.register(new GreenSelectionCommand());
        registry.register(new SnowSelectionCommand());
        registry.register(new SmoothSelectionCommand());
        registry.register(new LightSelectionCommand());
        registry.register(new MoveSelectionCommand());
        registry.register(new StackSelectionCommand());
        registry.register(new CloneSelectionCommand());
        registry.register(new CountSelectionCommand());
        registry.register(new DistrSelectionCommand());
        registry.register(new DeformSelectionCommand());
        registry.register(new LaySelectionCommand());
        registry.register(new OresSelectionCommand());
        registry.register(new FallSelectionCommand());
        registry.register(new FloraSelectionCommand());
        registry.register(new MazeSelectionCommand());
        registry.register(new GenerateSelectionCommand());
        registry.register(new LayersSelectionCommand());
        registry.register(new NoiseSelectionCommand());
        registry.register(new OreSelectionCommand());
        registry.register(new CavesSelectionCommand());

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
    /**
     * Membership test for a non-cuboid selection (union/intersection/difference of
     * boxes). pos1/pos2 hold only its bounding box, so without this, set/replace/...
     * filled the gaps between the boxes too. Applies to selection commands only;
     * shapes placed at a position are not clipped (as in WorldEdit).
     */
    public void setSelectionRegion(java.util.function.Predicate<BlockPos3i> contains) {
        this.selectionRegion = contains;
    }

    private java.util.function.Predicate<BlockPos3i> selectionRegion;

    public void setSelection(BlockPos3i pos1, BlockPos3i pos2) {
        this.selectionPos1 = pos1;
        this.selectionPos2 = pos2;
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
    public CompletableFuture<CommandResult> execute(String command) {
        String normalizedCmd = normalizeCommand(command);

        // Masks that read the world (#surface, >stone, $plains, #region...) see it through the
        // binding; unbound they fell back to passing everything.
        MaskBinding.bind(activeMask, worldAccess, selectionPos1, selectionPos2, selectionPos1,
            session != null ? session.getSourceId() : null);
        MaskBinding.bind(globalMask, worldAccess, selectionPos1, selectionPos2, selectionPos1,
            session != null ? session.getSourceId() : null);

        // Try Command Pattern registries first (Shape + Selection commands)
        ShapeCommandRegistry.CommandMatch shapeMatch = shapeCommandRegistry.findCommandWithMatcher(normalizedCmd);
        if (shapeMatch != null) {
            ShapeCommandContext context = new ShapeCommandContext(
                shapeMatch.matcher, session, blockProvider, worldAccess, currentPosition, activeMask, globalMask
            );
            return shapeMatch.command.execute(context);
        }

        SelectionCommandRegistry.CommandMatch selectionMatch = selectionCommandRegistry.findCommandWithMatcher(normalizedCmd);
        if (selectionMatch != null) {
            // Writes stay inside a non-cuboid selection, and pass the global mask (gmask):
            // WorldEdit applies //gmask to every edit, but set/replace/walls wrote
            // straight to the session and ignored it.
            java.util.function.Predicate<BlockPos3i> filter = selectionRegion;
            if (globalMask != null) {
                final Mask gm = globalMask;
                java.util.function.Predicate<BlockPos3i> inMask = pos -> {
                    Block cur = worldAccess.getBlock(pos);
                    return gm.test(pos, cur != null ? cur.getId() : "minecraft:air");
                };
                filter = filter == null ? inMask : filter.and(inMask);
            }
            if (filter != null) {
                session.setWriteFilter(filter);
            }
            SelectionCommandContext context = new SelectionCommandContext(
                selectionMatch.matcher, session, blockProvider, worldAccess, selectionPos1, selectionPos2, activeMask, globalMask
            ).withPlacement(currentPosition);
            return selectionMatch.command.execute(context);
        }

        // Handle remaining legacy commands that haven't been migrated yet (undo, redo, clearhistory, mask, gmask)
        return executeLegacyCommands(normalizedCmd);
    }

    /**
     * Execute legacy commands that haven't been migrated to Command Pattern yet.
     * This includes: undo, redo, clearhistory, mask, gmask, unmask
     */
    private CompletableFuture<CommandResult> executeLegacyCommands(String cmd) {
        try {
            // Undo command
            Matcher undoMatcher = UNDO_PATTERN.matcher(cmd);
            if (undoMatcher.matches()) {
                int times = undoMatcher.group(1) != null ? Integer.parseInt(undoMatcher.group(1)) : 1;
                Logger.getLogger(this.getClass().getSimpleName()).log(Level.FINE, "Executing undo command with times=" + times);
                return executeUndo(times);
            }

            // Redo command
            Matcher redoMatcher = REDO_PATTERN.matcher(cmd);
            if (redoMatcher.matches()) {
                int times = redoMatcher.group(1) != null ? Integer.parseInt(redoMatcher.group(1)) : 1;
                Logger.getLogger(this.getClass().getSimpleName()).log(Level.FINE, "Executing redo command with times=" + times);
                return executeRedo(times);
            }

            // Clear history command
            Matcher clearMatcher = CLEARHISTORY_PATTERN.matcher(cmd);
            if (clearMatcher.matches()) {
                Logger.getLogger(this.getClass().getSimpleName()).log(Level.FINE, "Executing clearhistory command");
                return executeClearHistory();
            }

            // Mask command
            Matcher maskMatcher = MASK_PATTERN.matcher(cmd);
            if (maskMatcher.matches()) {
                String expr = maskMatcher.group(1) != null ? maskMatcher.group(1).trim() : null;
                return executeMask(expr);
            }

            // Unmask command
            if (UNMASK_PATTERN.matcher(cmd).matches()) {
                return executeMask(null);
            }

            // Gmask command
            Matcher gmaskMatcher = GMASK_PATTERN.matcher(cmd);
            if (gmaskMatcher.matches()) {
                String expr = gmaskMatcher.group(1) != null ? gmaskMatcher.group(1).trim() : null;
                return executeGmask(expr);
            }

            // Try to give helpful error message for missing arguments
            String[] parts = WHITESPACE_PATTERN.split(cmd);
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
        String cmd = command.trim().toLowerCase(java.util.Locale.ROOT);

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
     * Undo: revert the last N changes.
     */
    private CompletableFuture<CommandResult> executeUndo(int times) {
        Logger logger = Logger.getLogger(this.getClass().getSimpleName());
        logger.log(Level.FINE, "Undo requested: times=" + times + ", sourceId=" + sourceId);

        if (historyService == null) {
            String msg = "History service not available";
            logger.log(Level.WARNING, msg);
            return CompletableFuture.completedFuture(new CommandResult(false, msg));
        }

        if (sourceId == null) {
            String msg = "Source ID not available";
            logger.log(Level.WARNING, msg);
            return CompletableFuture.completedFuture(new CommandResult(false, msg));
        }

        try {
            int undone = historyService.undo(sourceId, times, worldAccess);
            logger.log(Level.INFO, "Undo completed: " + undone + " operation(s)");

            if (undone == 0) {
                return CompletableFuture.completedFuture(new CommandResult(false, "No history to undo"));
            }

            return CompletableFuture.completedFuture(new CommandResult(true, "Undone " + undone + " operation(s)"));
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Error in undo: " + e.getMessage(), e);
            return CompletableFuture.completedFuture(new CommandResult(false, "Undo failed: " + e.getMessage()));
        }
    }

    /**
     * Redo: apply the next N changes that were undone.
     */
    private CompletableFuture<CommandResult> executeRedo(int times) {
        System.out.println("[REDO DEBUG] sourceId=" + sourceId + ", historyService=" + (historyService != null ? "AVAILABLE" : "NULL") + ", times=" + times);

        if (historyService == null || sourceId == null) {
            String msg = "History service not available (historyService=" + (historyService != null) + ", sourceId=" + sourceId + ")";
            System.out.println("[REDO ERROR] " + msg);
            return CompletableFuture.completedFuture(new CommandResult(false, msg));
        }

        try {
            int redone = historyService.redo(sourceId, times, worldAccess);
            Logger logger = Logger.getLogger(this.getClass().getSimpleName());
            logger.log(Level.INFO, "Redo completed: " + redone + " operation(s)");

            if (redone == 0) {
                return CompletableFuture.completedFuture(new CommandResult(false, "No history to redo"));
            }

            return CompletableFuture.completedFuture(new CommandResult(true, "Redone " + redone + " operation(s)"));
        } catch (Exception e) {
            Logger logger = Logger.getLogger(this.getClass().getSimpleName());
            logger.log(Level.SEVERE, "Error in redo: " + e.getMessage(), e);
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
            Logger.getLogger(this.getClass().getSimpleName()).log(Level.SEVERE, "Clear history failed", e);
            return CompletableFuture.completedFuture(new CommandResult(false, "Clear history failed: " + e.getMessage()));
        }
    }

    /**
     * mask [expression] — set per-operation mask.
     */
    private CompletableFuture<CommandResult> executeMask(String expression) {
        boolean clearing = expression == null || expression.isEmpty() || expression.equalsIgnoreCase("none");
        if (clearing) {
            this.activeMask = null;
            return CompletableFuture.completedFuture(new CommandResult(true, "Mask cleared"));
        }
        try {
            this.activeMask = MaskParser.parse(expression);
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
            this.globalMask = MaskParser.parse(expression);
            return CompletableFuture.completedFuture(new CommandResult(true, "Global mask set: " + expression));
        } catch (Exception e) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Invalid global mask expression: " + e.getMessage()));
        }
    }
}
