package dev.buildpali.core.logic.command.worldedit.handler;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import dev.buildpali.api.history.HistoryService;


import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.logic.command.worldedit.BlockProvider;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Locale;

/**
 * Handler for history-related commands (undo, redo, clearhistory).
 * Manages command history and allows reverting/reapplying changes.
 */
public class HistoryCommandHandler extends BaseCommandHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-history");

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

        return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.unknown_command"));
    }

    @Override
    public String getHandlerName() {
        return "HISTORY";
    }

    private String normalizeCommand(String command) {
        String cmd = command.trim().toLowerCase(Locale.ROOT);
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
            LOGGER.warn(msg);
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.history_unavailable"));
        }

        try {
            int undone = historyService.undo(sourceId, times, worldAccess);
            LOGGER.debug("Undo completed: " + undone + " operation(s)");

            if (undone == 0) {
                return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.nothing_to_undo"));
            }

            String done = "Undone " + undone + " operation(s)";
            return CompletableFuture.completedFuture(settled(done, "msg.history.undo.kept_others").withHistorySteps(-undone));
        } catch (InputException e) {   // its world is gone: said, and the edit stays on the list; its saved history is: skipped
            return CompletableFuture.completedFuture(CommandResult.refused(e.getKey(), e.getArgs()));
        } catch (Exception e) {
            LOGGER.error("Error in undo", e);
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.undo_failed", "detail", e));
        }
    }

    /**
     * Redo: apply the next N changes that were undone.
     */
    private CompletableFuture<CommandResult> executeRedo(int times) {
        if (historyService == null || sourceId == null) {
            String msg = "History service not available (historyService=" + (historyService != null) + ", sourceId=" + sourceId + ")";
            LOGGER.warn(msg);
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.history_unavailable"));
        }

        try {
            int redone = historyService.redo(sourceId, times, worldAccess);
            LOGGER.debug("Redo completed: " + redone + " operation(s)");

            if (redone == 0) {
                return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.nothing_to_redo"));
            }

            String done = "Redone " + redone + " operation(s)";
            return CompletableFuture.completedFuture(settled(done, "msg.history.redo.over_others").withHistorySteps(redone));
        } catch (InputException e) {
            return CompletableFuture.completedFuture(CommandResult.refused(e.getKey(), e.getArgs()));
        } catch (Exception e) {
            LOGGER.error("Error in redo", e);
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.redo_failed", "detail", e));
        }
    }

    /**
     * The result of an undo or redo, with a note on the cells settled against other players' edits ({@code othersKey})
     * and ones on the cells left because they changed since a step from before the restart and on edits skipped because
     * their files are broken.
     */
    private CommandResult settled(String done, String othersKey) {
        if (!(historyService instanceof HistoryServiceImpl)) return new CommandResult(true, done);
        HistoryServiceImpl history = (HistoryServiceImpl) historyService;
        int others = history.lastAcrossOthers(sourceId), changed = history.lastChangedSince(sourceId);
        CommandResult since = changed > 0 ? CommandResult.noted(done, "msg.history.changed_since", "count", changed) : null;
        java.util.List<String> broken = history.lastSkipped(sourceId);
        CommandResult skipped = broken.isEmpty() ? null
            : CommandResult.noted(done, "msg.history.skipped", "count", broken.size(), "edits", String.join("; ", broken));
        CommandResult notes = since != null ? since.and(skipped) : skipped;
        if (others == 0) return notes != null ? notes : new CommandResult(true, done);
        return CommandResult.noted(done, othersKey, "count", others).and(notes);
    }

    /**
     * Clear history for the current source.
     */
    private CompletableFuture<CommandResult> executeClearHistory() {
        if (historyService == null || sourceId == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.history_unavailable"));
        }

        try {
            historyService.clearHistory(sourceId);
            LOGGER.debug("History cleared for sourceId=" + sourceId);
            return CompletableFuture.completedFuture(new CommandResult(true, "History cleared"));
        } catch (Exception e) {
            LOGGER.error("Error clearing history", e);
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.clear_failed", "detail", e));
        }
    }
}
