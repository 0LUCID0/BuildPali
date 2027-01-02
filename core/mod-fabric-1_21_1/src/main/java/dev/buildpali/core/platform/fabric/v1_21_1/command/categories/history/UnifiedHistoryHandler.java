package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history;

import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.BasicClipboardActionHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.ToolHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService;
import java.util.Locale;
import java.util.function.IntSupplier;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.logic.clipboard.ClipboardHistory;

/**
 * Handles unified undo, redo, clear all, and summary status.
 */
public final class UnifiedHistoryHandler {
    private UnifiedHistoryHandler() {}

    /**
     * Unified undo that automatically detects type or uses specified type.
     * Types: "auto" (default), "block", "sel", "all"
     */
    public static int executeUnified(CommandContext<ServerCommandSource> ctx, String type, int times) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();

        if (times < 1) return 0;

        switch (type.toLowerCase(Locale.ROOT)) {
            case "auto":
                return step(ctx, player, times, false);
            case "selection":
                return repeat(times, () -> SelectionHistoryHandler.moveSelection(player, false));
            case "clipboard":
                return BasicClipboardActionHandler.inTurn(ctx, c -> repeat(times, () -> BasicClipboardActionHandler.executeHistoryUndo(ctx)));
            case "tool":
                return repeat(times, () -> ToolHistoryHandler.executeToolHistoryUndo(ctx));
            case "block":
                return undoBlock(ctx, times);
            case "all": {
                int result = 0;
                if (UnifiedHistoryService.selectionChanges(playerId, false) > 0) {
                    result = SelectionHistoryHandler.moveSelection(player, false);
                    if (result > 0 && times > 1) {
                        undoBlock(ctx, times - 1);
                    }
                } else {
                    result = undoBlock(ctx, times);
                }
                return result;
            }
            default:
                player.sendMessage(BuildPaliCoreFabricMod.msg("error.invalid.type", "type", type), false);
                return 0;
        }
    }

    /**
     * Unified redo that automatically detects type or uses specified type.
     * Types: "auto" (default), "block", "sel", "all"
     */
    public static int executeRedoUnified(CommandContext<ServerCommandSource> ctx, String type, int times) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();

        if (times < 1) return 0;

        switch (type.toLowerCase(Locale.ROOT)) {
            case "auto":
                return step(ctx, player, times, true);
            case "selection":
                return repeat(times, () -> SelectionHistoryHandler.moveSelection(player, true));
            case "clipboard":
                return BasicClipboardActionHandler.inTurn(ctx, c -> repeat(times, () -> BasicClipboardActionHandler.executeHistoryRedo(ctx)));
            case "tool":
                return repeat(times, () -> ToolHistoryHandler.executeToolHistoryRedo(ctx));
            case "block":
                return redoBlock(ctx, times);
            case "all": {
                int result = 0;
                if (UnifiedHistoryService.selectionChanges(playerId, true) > 0) {
                    result = SelectionHistoryHandler.moveSelection(player, true);
                    if (result > 0 && times > 1) {
                        redoBlock(ctx, times - 1);
                    }
                } else {
                    result = redoBlock(ctx, times);
                }
                return result;
            }
            default:
                player.sendMessage(BuildPaliCoreFabricMod.msg("error.invalid.type", "type", type), false);
                return 0;
        }
    }

    private static int repeat(int times, IntSupplier step) {
        int done = 0;
        for (int i = 0; i < times; i++) {
            if (step.getAsInt() == 0) break;
            done++;
        }
        return done > 0 ? 1 : 0;
    }

    /**
     * Takes the player's last {@code times} steps back ({@code redo}: does them again), newest first, be they edits or
     * selection changes.
     */
    private static int step(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity player, int times, boolean redo) {
        String playerId = player.getUuidAsString();
        int result = 0;
        for (int left = times; left > 0; ) {
            // an edit still running or waiting is the latest thing done, though its step isn't written until it ends
            var queue = PlayerWorkQueue.get(playerId);
            boolean toCome = queue != null && (redo ? queue.ahead().undone() : queue.ahead().edits()) > 0;
            UnifiedHistoryService.Type next = toCome ? null : UnifiedHistoryService.next(playerId, redo);
            if (next == UnifiedHistoryService.Type.SELECTION_CHANGE) {
                result |= SelectionHistoryHandler.moveSelection(player, redo);
                left--;
                continue;
            }
            int edits = next == null ? left : Math.min(left, UnifiedHistoryService.editsInARow(playerId, redo));
            result |= block(ctx, edits, redo);
            left -= edits;
        }
        return result;
    }

    public static int undoBlock(CommandContext<ServerCommandSource> ctx, int times) {
        return block(ctx, times, false);
    }

    public static int redoBlock(CommandContext<ServerCommandSource> ctx, int times) {
        return block(ctx, times, true);
    }

    private static int block(CommandContext<ServerCommandSource> ctx, int times, boolean redo) {
        String command = (redo ? "redo " : "undo ") + times;
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return BuildPaliCoreFabricMod.executeShapeCommand(ctx, command);
        String playerId = player.getUuidAsString();
        var queue = PlayerWorkQueue.get(playerId);
        boolean toCome = queue != null && (redo ? queue.ahead().undone() : queue.ahead().edits()) > 0;
        if (toCome) {   // its step is there when this has had its turn
            return BuildPaliCoreFabricMod.executeShapeCommand(ctx, command, () -> ctx.getSource().getServer().execute(
                () -> UnifiedHistoryService.moveBlockEdits(playerId, times, redo)));
        }
        UnifiedHistoryService.moveBlockEdits(playerId, times, redo);
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, command);
    }

    public static int executeHistoryInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();

        int selUndo = UnifiedHistoryService.selectionChanges(playerId, false);
        int selRedo = UnifiedHistoryService.selectionChanges(playerId, true);
        int toolUndo = ToolHistoryService.getUndoCount(playerId);
        int toolRedo = ToolHistoryService.getRedoCount(playerId);

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.info.header"), false);
        int edits = CommandServices.getHistoryService().undoList(playerId, 10_000).size();
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.info.edit", "count", String.valueOf(edits)), false);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.info.sel",
            "undo", String.valueOf(selUndo), "redo", String.valueOf(selRedo)), false);
        var clipboards = BuildPaliCoreFabricMod.getClipboardManager();
        int slots = clipboards == null ? 0 : clipboards.listNamedClipboards(playerId).size();
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.info.clip", "count", String.valueOf(slots)), false);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.info.tool",
            "undo", String.valueOf(toolUndo), "redo", String.valueOf(toolRedo)), false);

        return 1;
    }

    public static int executeClearAll(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        UnifiedHistoryService.clear(playerId, UnifiedHistoryService.Type.SELECTION_CHANGE);
        ToolHistoryService.clearHistory(playerId);
        BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clearhistory");
        ClipboardEngine.inTurn(player, () -> {
            ClipboardHistory.clear(playerId);
            return 1;
        });

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.clearall.success"), false);
        return 1;
    }
}