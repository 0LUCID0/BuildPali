package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BrushHistoryService;

/**
 * History commands - unified history management for all operations.
 * Structure: /bp history <subcommand> ...
 *
 * Subcommands:
 * - undo, redo: Block edit history
 * - clear: Clear all history
 * - sel: Selection history (undo/redo/clear)
 * - clip: Clipboard history (list/undo/redo/slot/clear)
 * - brush: Brush binding history (undo/redo/clear)
 * - info: Show all history status
 */
public final class HistoryCommands {
    private HistoryCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> history = CommandManager.literal("history")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.history", 2))
            .executes(HistoryCommands::executeHistoryInfo);

        // ========== BLOCK EDIT HISTORY (primary) ==========

        // /bp history undo [times]
        history.then(CommandManager.literal("undo")
            .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "undo 1"))
            .then(CommandManager.argument("times", IntegerArgumentType.integer(1, 1000))
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx,
                    "undo " + IntegerArgumentType.getInteger(ctx, "times")))));

        // /bp history redo [times]
        history.then(CommandManager.literal("redo")
            .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "redo 1"))
            .then(CommandManager.argument("times", IntegerArgumentType.integer(1, 1000))
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx,
                    "redo " + IntegerArgumentType.getInteger(ctx, "times")))));

        // /bp history clear - clear block edit history
        history.then(CommandManager.literal("clear")
            .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clearhistory")));

        // /bp history info - show all history status
        history.then(CommandManager.literal("info")
            .executes(HistoryCommands::executeHistoryInfo));

        // ========== SELECTION HISTORY ==========

        // /bp history sel
        history.then(CommandManager.literal("sel")
            .executes(HistoryCommands::executeSelHistoryInfo)
            // /bp history sel undo
            .then(CommandManager.literal("undo")
                .executes(HistoryCommands::executeSelHistoryUndo))
            // /bp history sel redo
            .then(CommandManager.literal("redo")
                .executes(HistoryCommands::executeSelHistoryRedo))
            // /bp history sel clear
            .then(CommandManager.literal("clear")
                .executes(HistoryCommands::executeSelHistoryClear)));

        // ========== CLIPBOARD HISTORY ==========

        // /bp history clip
        history.then(CommandManager.literal("clip")
            .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory list"))
            // /bp history clip list
            .then(CommandManager.literal("list")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory list")))
            // /bp history clip undo
            .then(CommandManager.literal("undo")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory undo")))
            // /bp history clip redo
            .then(CommandManager.literal("redo")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory redo")))
            // /bp history clip slot <index>
            .then(CommandManager.literal("slot")
                .then(CommandManager.argument("index", IntegerArgumentType.integer(0, 9))
                    .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx,
                        "cliphistory slot " + IntegerArgumentType.getInteger(ctx, "index")))))
            // /bp history clip clear
            .then(CommandManager.literal("clear")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory clear"))));

        // ========== BRUSH HISTORY ==========

        // /bp history brush
        history.then(CommandManager.literal("brush")
            .executes(HistoryCommands::executeBrushHistoryInfo)
            // /bp history brush undo
            .then(CommandManager.literal("undo")
                .executes(HistoryCommands::executeBrushHistoryUndo))
            // /bp history brush redo
            .then(CommandManager.literal("redo")
                .executes(HistoryCommands::executeBrushHistoryRedo))
            // /bp history brush clear
            .then(CommandManager.literal("clear")
                .executes(HistoryCommands::executeBrushHistoryClear)));

        // ========== CLEAR ALL ==========

        // /bp history clearall - clear all types of history
        history.then(CommandManager.literal("clearall")
            .executes(HistoryCommands::executeClearAll));

        // Register the history category
        parent.then(history);
    }

    // ========== History Info ==========

    private static int executeHistoryInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();

        // Get history counts
        int selUndo = SelectionHistoryService.getUndoCount(playerId);
        int selRedo = SelectionHistoryService.getRedoCount(playerId);
        int brushUndo = BrushHistoryService.getUndoCount(playerId);
        int brushRedo = BrushHistoryService.getRedoCount(playerId);

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.info.header"), false);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.info.edit"), false);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.info.sel",
            "undo", String.valueOf(selUndo), "redo", String.valueOf(selRedo)), false);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.info.clip"), false);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.info.brush",
            "undo", String.valueOf(brushUndo), "redo", String.valueOf(brushRedo)), false);

        return 1;
    }

    // ========== Selection History ==========

    private static int executeSelHistoryInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        int undoCount = SelectionHistoryService.getUndoCount(playerId);
        int redoCount = SelectionHistoryService.getRedoCount(playerId);

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.sel.info",
            "undo", String.valueOf(undoCount), "redo", String.valueOf(redoCount)), false);
        return 1;
    }

    private static int executeSelHistoryUndo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionHistoryService.SelectionState prevState = SelectionHistoryService.undo(playerId);
        if (prevState == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.undo.none"), false);
            return 0;
        }

        if (prevState.getPos1() != null) {
            BuildPaliCoreFabricMod.setPlayerPos1(playerId, prevState.getPos1());
        }
        if (prevState.getPos2() != null) {
            BuildPaliCoreFabricMod.setPlayerPos2(playerId, prevState.getPos2());
        }

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.undo.success"), false);
        return 1;
    }

    private static int executeSelHistoryRedo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionHistoryService.SelectionState nextState = SelectionHistoryService.redo(playerId);
        if (nextState == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.redo.none"), false);
            return 0;
        }

        if (nextState.getPos1() != null) {
            BuildPaliCoreFabricMod.setPlayerPos1(playerId, nextState.getPos1());
        }
        if (nextState.getPos2() != null) {
            BuildPaliCoreFabricMod.setPlayerPos2(playerId, nextState.getPos2());
        }

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.redo.success"), false);
        return 1;
    }

    private static int executeSelHistoryClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionHistoryService.clearHistory(playerId);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.sel.cleared"), false);
        return 1;
    }

    // ========== Brush History ==========

    private static int executeBrushHistoryInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        int undoCount = BrushHistoryService.getUndoCount(playerId);
        int redoCount = BrushHistoryService.getRedoCount(playerId);

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.brush.info",
            "undo", String.valueOf(undoCount), "redo", String.valueOf(redoCount)), false);
        return 1;
    }

    private static int executeBrushHistoryUndo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        BrushHistoryService.BrushState prevState = BrushHistoryService.undo(playerId);
        if (prevState == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.brush.history.undo.none"), false);
            return 0;
        }

        // Note: Actual brush restoration requires BrushManager access
        // This is handled in BrushCommands for now
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.brush.history.undo.success"), false);
        return 1;
    }

    private static int executeBrushHistoryRedo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        BrushHistoryService.BrushState nextState = BrushHistoryService.redo(playerId);
        if (nextState == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.brush.history.redo.none"), false);
            return 0;
        }

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.brush.history.redo.success"), false);
        return 1;
    }

    private static int executeBrushHistoryClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        BrushHistoryService.clearHistory(playerId);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.brush.cleared"), false);
        return 1;
    }

    // ========== Clear All ==========

    private static int executeClearAll(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        // Clear all history types
        SelectionHistoryService.clearHistory(playerId);
        BrushHistoryService.clearHistory(playerId);
        BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clearhistory");
        BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory clear");

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.clearall.success"), false);
        return 1;
    }
}
