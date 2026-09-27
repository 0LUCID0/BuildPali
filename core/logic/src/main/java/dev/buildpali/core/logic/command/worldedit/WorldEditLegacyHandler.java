package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.handler.HistoryCommandHandler;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Handles legacy WorldEdit command execution, including history (undo/redo), masks, and syntax error messages.
 */
public final class WorldEditLegacyHandler {

    private static final Pattern UNDO_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?undo(?:\\s+(\\d+))?$");
    private static final Pattern REDO_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?redo(?:\\s+(\\d+))?$");
    private static final Pattern CLEARHISTORY_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?clearhistory$");
    private static final Pattern MASK_PATTERN   = Pattern.compile("^mask(?:\\s+(.+))?$");
    private static final Pattern UNMASK_PATTERN = Pattern.compile("^unmask$");
    private static final Pattern GMASK_PATTERN  = Pattern.compile("^gmask(?:\\s+(.+))?$");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    private WorldEditLegacyHandler() {}

    public static CompletableFuture<CommandResult> executeLegacyCommands(
            String cmd,
            AsyncEditSession session,
            BlockProvider blockProvider,
            WorldAccess worldAccess,
            String sourceId,
            BlockPos3i currentPosition,
            HistoryService historyService,
            Consumer<Mask> activeMaskSetter,
            Consumer<Mask> globalMaskSetter) {

        try {
            // Undo command
            Matcher undoMatcher = UNDO_PATTERN.matcher(cmd);
            if (undoMatcher.matches()) {
                int times = undoMatcher.group(1) != null ? Integer.parseInt(undoMatcher.group(1)) : 1;
                Logger.getLogger(WorldEditLegacyHandler.class.getSimpleName()).log(Level.FINE, "Executing undo command with times=" + times);
                return executeUndo(session, blockProvider, worldAccess, sourceId, currentPosition, historyService, times);
            }

            // Redo command
            Matcher redoMatcher = REDO_PATTERN.matcher(cmd);
            if (redoMatcher.matches()) {
                int times = redoMatcher.group(1) != null ? Integer.parseInt(redoMatcher.group(1)) : 1;
                Logger.getLogger(WorldEditLegacyHandler.class.getSimpleName()).log(Level.FINE, "Executing redo command with times=" + times);
                return executeRedo(session, blockProvider, worldAccess, sourceId, currentPosition, historyService, times);
            }

            // Clear history command
            Matcher clearMatcher = CLEARHISTORY_PATTERN.matcher(cmd);
            if (clearMatcher.matches()) {
                Logger.getLogger(WorldEditLegacyHandler.class.getSimpleName()).log(Level.FINE, "Executing clearhistory command");
                return executeClearHistory(session, blockProvider, worldAccess, sourceId, currentPosition, historyService);
            }

            // Mask command
            Matcher maskMatcher = MASK_PATTERN.matcher(cmd);
            if (maskMatcher.matches()) {
                String expr = maskMatcher.group(1) != null ? maskMatcher.group(1).trim() : null;
                return executeMask(expr, activeMaskSetter);
            }

            // Unmask command
            if (UNMASK_PATTERN.matcher(cmd).matches()) {
                return executeMask(null, activeMaskSetter);
            }

            // Gmask command
            Matcher gmaskMatcher = GMASK_PATTERN.matcher(cmd);
            if (gmaskMatcher.matches()) {
                String expr = gmaskMatcher.group(1) != null ? gmaskMatcher.group(1).trim() : null;
                return executeGmask(expr, globalMaskSetter);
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

    private static CompletableFuture<CommandResult> executeUndo(
            AsyncEditSession session, BlockProvider blockProvider, WorldAccess worldAccess,
            String sourceId, BlockPos3i currentPosition, HistoryService historyService, int times) {
        return new HistoryCommandHandler(
            session, blockProvider, worldAccess, sourceId, currentPosition, historyService
        ).handle(null, "undo " + times);
    }

    private static CompletableFuture<CommandResult> executeRedo(
            AsyncEditSession session, BlockProvider blockProvider, WorldAccess worldAccess,
            String sourceId, BlockPos3i currentPosition, HistoryService historyService, int times) {
        return new HistoryCommandHandler(
            session, blockProvider, worldAccess, sourceId, currentPosition, historyService
        ).handle(null, "redo " + times);
    }

    private static CompletableFuture<CommandResult> executeClearHistory(
            AsyncEditSession session, BlockProvider blockProvider, WorldAccess worldAccess,
            String sourceId, BlockPos3i currentPosition, HistoryService historyService) {
        return new HistoryCommandHandler(
            session, blockProvider, worldAccess, sourceId, currentPosition, historyService
        ).handle(null, "clearhistory");
    }

    private static CompletableFuture<CommandResult> executeMask(String expression, Consumer<Mask> activeMaskSetter) {
        boolean clearing = expression == null || expression.isEmpty() || expression.equalsIgnoreCase("none");
        if (clearing) {
            activeMaskSetter.accept(null);
            return CompletableFuture.completedFuture(new CommandResult(true, "Mask cleared"));
        }
        try {
            Mask mask = MaskParser.parse(expression);
            activeMaskSetter.accept(mask);
            return CompletableFuture.completedFuture(new CommandResult(true, "Mask set: " + expression));
        } catch (Exception e) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Invalid mask expression: " + e.getMessage()));
        }
    }

    private static CompletableFuture<CommandResult> executeGmask(String expression, Consumer<Mask> globalMaskSetter) {
        boolean clearing = expression == null || expression.isEmpty() || expression.equalsIgnoreCase("none");
        if (clearing) {
            globalMaskSetter.accept(null);
            return CompletableFuture.completedFuture(new CommandResult(true, "Global mask cleared"));
        }
        try {
            Mask mask = MaskParser.parse(expression);
            globalMaskSetter.accept(mask);
            return CompletableFuture.completedFuture(new CommandResult(true, "Global mask set: " + expression));
        } catch (Exception e) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Invalid global mask expression: " + e.getMessage()));
        }
    }
}
