package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history;

import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.BasicClipboardActionHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.ToolHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService;
import java.util.Locale;
import java.util.function.IntSupplier;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardHistory;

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
            case "auto": {
                // an edit still running or waiting is the latest thing done, though its history isn't written until it
                // ends: "edit set" then "history undo" at once undid the selection before it, and left the edit. The
                // block undo waits in the job queue behind it.
                var queue = PlayerWorkQueue.get(playerId);
                if (queue != null && (queue.getActiveCount() > 0 || queue.getQueuedCount() > 0)) return undoBlock(ctx, times);
                // Smart detection: try in order: sel, block
                UnifiedHistoryService.HistoryEntry.Type lastType = UnifiedHistoryService.getUndoType(playerId);
                if (lastType == UnifiedHistoryService.HistoryEntry.Type.SELECTION_CHANGE) {
                    return SelectionHistoryHandler.undoSelection(ctx, playerId, player);
                } else if (lastType == UnifiedHistoryService.HistoryEntry.Type.BLOCK_EDIT) {
                    return undoBlock(ctx, times);
                } else if (SelectionHistoryService.hasSelectionUndo(playerId)) {
                    return SelectionHistoryHandler.undoSelection(ctx, playerId, player);
                } else {
                    return undoBlock(ctx, times);
                }
            }
            case "selection":
                return repeat(times, () -> SelectionHistoryHandler.undoSelection(ctx, playerId, player));
            case "clipboard":
                return BasicClipboardActionHandler.inTurn(ctx, c -> repeat(times, () -> BasicClipboardActionHandler.executeHistoryUndo(ctx)));
            case "tool":
                return repeat(times, () -> ToolHistoryHandler.executeToolHistoryUndo(ctx));
            case "block":
                return undoBlock(ctx, times);
            case "all": {
                int result = 0;
                if (SelectionHistoryService.hasSelectionUndo(playerId)) {
                    result = SelectionHistoryHandler.undoSelection(ctx, playerId, player);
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
            case "auto": {
                // a block undo still running or waiting is what was undone last (see executeUnified)
                var queue = PlayerWorkQueue.get(playerId);
                if (queue != null && (queue.getActiveCount() > 0 || queue.getQueuedCount() > 0)) return redoBlock(ctx, times);
                // Redo what was undone last — the top of the *redo* stack.
                UnifiedHistoryService.HistoryEntry.Type lastType = UnifiedHistoryService.getRedoType(playerId);
                if (lastType != null) {
                    if (lastType == UnifiedHistoryService.HistoryEntry.Type.SELECTION_CHANGE) {
                        return SelectionHistoryHandler.redoSelection(ctx, playerId, player);
                    } else if (lastType == UnifiedHistoryService.HistoryEntry.Type.BLOCK_EDIT) {
                        return redoBlock(ctx, times);
                    }
                }
                if (SelectionHistoryService.hasSelectionRedo(playerId)) {
                    return SelectionHistoryHandler.redoSelection(ctx, playerId, player);
                } else {
                    return redoBlock(ctx, times);
                }
            }
            case "selection":
                return repeat(times, () -> SelectionHistoryHandler.redoSelection(ctx, playerId, player));
            case "clipboard":
                return BasicClipboardActionHandler.inTurn(ctx, c -> repeat(times, () -> BasicClipboardActionHandler.executeHistoryRedo(ctx)));
            case "tool":
                return repeat(times, () -> ToolHistoryHandler.executeToolHistoryRedo(ctx));
            case "block":
                return redoBlock(ctx, times);
            case "all": {
                int result = 0;
                if (SelectionHistoryService.hasSelectionRedo(playerId)) {
                    result = SelectionHistoryHandler.redoSelection(ctx, playerId, player);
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

    public static int undoBlock(CommandContext<ServerCommandSource> ctx, int times) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player != null) UnifiedHistoryService.undoBlockEdits(player.getUuidAsString(), times);
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "undo " + times);
    }

    public static int redoBlock(CommandContext<ServerCommandSource> ctx, int times) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player != null) UnifiedHistoryService.redoBlockEdits(player.getUuidAsString(), times);
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "redo " + times);
    }

    public static int executeHistoryInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();

        int selUndo = SelectionHistoryService.getUndoCount(playerId);
        int selRedo = SelectionHistoryService.getRedoCount(playerId);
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

        SelectionHistoryService.clearHistory(playerId);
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