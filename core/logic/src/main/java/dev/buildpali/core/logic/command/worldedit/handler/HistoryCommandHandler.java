package dev.buildpali.core.logic.command.worldedit.handler;
import dev.buildpali.api.history.HistoryService;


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
 * Handler for history-related commands (undo, redo, clearhistory).
 * Manages command history and allows reverting/reapplying changes.
 */
public class HistoryCommandHandler extends BaseCommandHandler {
    private static final Logger LOGGER = Logger.getLogger(HistoryCommandHandler.class.getSimpleName());

    private static final Pattern UNDO_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?undo(?:\\s+(\\d+))?$");
    private static final Pattern REDO_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?redo(?:\\s+(\\d+))?$");
    private static final Pattern CLEARHISTORY_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?clearhistory$");

    private final HistoryService historyService;

    public HistoryCommandHandler(AsyncEditSession session, BlockProvider blockProvider,
                               WorldAccess worldAccess, String sourceId, BlockPos3i currentPosition,
                               HistoryService historyService) {
        super(session, blockProvider, worldAccess, sourceId, currentPosition);
        this.historyService = historyService;
    }

    @Override
    public boolean canHandle(String command) {
        String cmd = normalizeCommand(command);
        return UNDO_PATTERN.matcher(cmd).matches() ||
               REDO_PATTERN.matcher(cmd).matches() ||
               CLEARHISTORY_PATTERN.matcher(cmd).matches();
    }

    @Override
    public CompletableFuture<CommandResult> handle(Matcher matcher, String command) {
        String cmd = normalizeCommand(command);

        Matcher m = UNDO_PATTERN.matcher(cmd);
        if (m.matches()) {
            int times = m.group(1) != null ? Integer.parseInt(m.group(1)) : 1;
            return executeUndo(times);
        }

        m = REDO_PATTERN.matcher(cmd);
        if (m.matches()) {
            int times = m.group(1) != null ? Integer.parseInt(m.group(1)) : 1;
            return executeRedo(times);
        }

        m = CLEARHISTORY_PATTERN.matcher(cmd);
        if (m.matches()) {
            return executeClearHistory();
        }

        return CompletableFuture.completedFuture(new CommandResult(false, "Unknown history command"));
    }

    @Override
    public String getHandlerName() {
        return "HISTORY";
    }

    private String normalizeCommand(String command) {
        String cmd = command.trim().toLowerCase(java.util.Locale.ROOT);
        if (cmd.startsWith("bp ")) cmd = cmd.substring(3).trim();
        else if (cmd.startsWith("/bp ")) cmd = cmd.substring(4).trim();
        else if (cmd.startsWith("/")) cmd = cmd.substring(1).trim();
        return cmd;
    }

    /**
     * Undo: revert the last N commands.
     */
    private CompletableFuture<CommandResult> executeUndo(int times) {
        if (historyService == null || sourceId == null) {
            String msg = "History service not available (historyService=" + (historyService != null) + ", sourceId=" + sourceId + ")";
            LOGGER.log(Level.WARNING, msg);
            return CompletableFuture.completedFuture(new CommandResult(false, msg));
        }

        try {
            int undone = historyService.undo(sourceId, times, worldAccess);
            LOGGER.log(Level.INFO, "Undo completed: " + undone + " operation(s)");

            if (undone == 0) {
                return CompletableFuture.completedFuture(new CommandResult(false, "No history to undo"));
            }

            return CompletableFuture.completedFuture(new CommandResult(true, "Undone " + undone + " operation(s)"));
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in undo: " + e.getMessage(), e);
            return CompletableFuture.completedFuture(new CommandResult(false, "Undo failed: " + e.getMessage()));
        }
    }

    /**
     * Redo: apply the next N changes that were undone.
     */
    private CompletableFuture<CommandResult> executeRedo(int times) {
        if (historyService == null || sourceId == null) {
            String msg = "History service not available (historyService=" + (historyService != null) + ", sourceId=" + sourceId + ")";
            LOGGER.log(Level.WARNING, msg);
            return CompletableFuture.completedFuture(new CommandResult(false, msg));
        }

        try {
            int redone = historyService.redo(sourceId, times, worldAccess);
            LOGGER.log(Level.INFO, "Redo completed: " + redone + " operation(s)");

            if (redone == 0) {
                return CompletableFuture.completedFuture(new CommandResult(false, "No history to redo"));
            }

            return CompletableFuture.completedFuture(new CommandResult(true, "Redone " + redone + " operation(s)"));
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in redo: " + e.getMessage(), e);
            return CompletableFuture.completedFuture(new CommandResult(false, "Redo failed: " + e.getMessage()));
        }
    }

    /**
     * Clear history for the current source.
     */
    private CompletableFuture<CommandResult> executeClearHistory() {
        if (historyService == null || sourceId == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "History service not available"));
        }

        try {
            historyService.clearHistory(sourceId);
            LOGGER.log(Level.INFO, "History cleared for sourceId=" + sourceId);
            return CompletableFuture.completedFuture(new CommandResult(true, "History cleared"));
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error clearing history: " + e.getMessage(), e);
            return CompletableFuture.completedFuture(new CommandResult(false, "Clear history failed: " + e.getMessage()));
        }
    }
}
