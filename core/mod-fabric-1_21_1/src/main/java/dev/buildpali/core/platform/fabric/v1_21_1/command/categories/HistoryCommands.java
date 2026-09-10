package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.logic.history.SnapshotManager;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history.BrushHistoryHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history.HistoryBranchHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history.HistorySnapshotHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history.SelectionHistoryHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history.StrokeHistoryHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history.UnifiedHistoryHandler;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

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
            .executes(UnifiedHistoryHandler::executeHistoryInfo);

        // ========== UNIFIED UNDO/REDO (smart detection) ==========

        // /bp history undo [type] [times]
        history.then(CommandManager.literal("undo")
            .executes(ctx -> UnifiedHistoryHandler.executeUnified(ctx, "auto", 1))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    builder.suggest("auto").suggest("block").suggest("sel").suggest("all");
                    return builder.buildFuture();
                })
                .executes(ctx -> UnifiedHistoryHandler.executeUnified(ctx, StringArgumentType.getString(ctx, "type"), 1))
                .then(CommandManager.argument("times", IntegerArgumentType.integer(1, 1000))
                    .executes(ctx -> UnifiedHistoryHandler.executeUnified(ctx, StringArgumentType.getString(ctx, "type"),
                        IntegerArgumentType.getInteger(ctx, "times"))))));

        // /bp history redo [type] [times]
        history.then(CommandManager.literal("redo")
            .executes(ctx -> UnifiedHistoryHandler.executeRedoUnified(ctx, "auto", 1))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    builder.suggest("auto").suggest("block").suggest("sel").suggest("all");
                    return builder.buildFuture();
                })
                .executes(ctx -> UnifiedHistoryHandler.executeRedoUnified(ctx, StringArgumentType.getString(ctx, "type"), 1))
                .then(CommandManager.argument("times", IntegerArgumentType.integer(1, 1000))
                    .executes(ctx -> UnifiedHistoryHandler.executeRedoUnified(ctx, StringArgumentType.getString(ctx, "type"),
                        IntegerArgumentType.getInteger(ctx, "times"))))));

        // ========== LEGACY BLOCK EDIT HISTORY (for compatibility) ==========

        // /bp history block undo [times]
        history.then(CommandManager.literal("block")
            .then(CommandManager.literal("undo")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "undo 1"))
                .then(CommandManager.argument("times", IntegerArgumentType.integer(1, 1000))
                    .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx,
                        "undo " + IntegerArgumentType.getInteger(ctx, "times")))))
            // /bp history block redo [times]
            .then(CommandManager.literal("redo")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "redo 1"))
                .then(CommandManager.argument("times", IntegerArgumentType.integer(1, 1000))
                    .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx,
                        "redo " + IntegerArgumentType.getInteger(ctx, "times")))))
            // /bp history block clear
            .then(CommandManager.literal("clear")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clearhistory"))));

        // /bp history clear - clear all history
        history.then(CommandManager.literal("clear")
            .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clearhistory")));

        // /bp history info - show all history status
        history.then(CommandManager.literal("info")
            .executes(UnifiedHistoryHandler::executeHistoryInfo));

        // ========== SELECTION HISTORY ==========

        history.then(CommandManager.literal("sel")
            .executes(SelectionHistoryHandler::executeSelHistoryInfo)
            .then(CommandManager.literal("undo")
                .executes(SelectionHistoryHandler::executeSelHistoryUndo))
            .then(CommandManager.literal("redo")
                .executes(SelectionHistoryHandler::executeSelHistoryRedo))
            .then(CommandManager.literal("clear")
                .executes(SelectionHistoryHandler::executeSelHistoryClear)));

        // ========== CLIPBOARD HISTORY ==========

        history.then(CommandManager.literal("clip")
            .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory list"))
            .then(CommandManager.literal("list")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory list")))
            .then(CommandManager.literal("undo")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory undo")))
            .then(CommandManager.literal("redo")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory redo")))
            .then(CommandManager.literal("slot")
                .then(CommandManager.argument("index", IntegerArgumentType.integer(0, 9))
                    .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx,
                        "cliphistory slot " + IntegerArgumentType.getInteger(ctx, "index")))))
            .then(CommandManager.literal("clear")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory clear"))));

        // ========== BRUSH HISTORY ==========

        history.then(CommandManager.literal("brush")
            .executes(BrushHistoryHandler::executeBrushHistoryInfo)
            .then(CommandManager.literal("undo")
                .executes(BrushHistoryHandler::executeBrushHistoryUndo))
            .then(CommandManager.literal("redo")
                .executes(BrushHistoryHandler::executeBrushHistoryRedo))
            .then(CommandManager.literal("clear")
                .executes(BrushHistoryHandler::executeBrushHistoryClear)));

        // ========== STROKE GROUPING (AXIOM-style: many edits -> one undo) ==========

        history.then(CommandManager.literal("stroke")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "history", "stroke"))
            .then(CommandManager.literal("begin").executes(StrokeHistoryHandler::begin))
            .then(CommandManager.literal("end").executes(StrokeHistoryHandler::end)));

        // ========== CLEAR ALL ==========

        history.then(CommandManager.literal("clearall")
            .executes(UnifiedHistoryHandler::executeClearAll));

        // ========== BRANCH (undo tree) ==========

        history.then(CommandManager.literal("branches")
            .executes(HistoryBranchHandler::executeListBranches));

        history.then(CommandManager.literal("branch")
            .executes(HistoryBranchHandler::executeListBranches));

        history.then(CommandManager.literal("switch")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "history", "switch"))
            .then(CommandManager.argument("index", IntegerArgumentType.integer(0, 99))
                .executes(ctx -> HistoryBranchHandler.executeSwitchBranch(ctx,
                        IntegerArgumentType.getInteger(ctx, "index")))));

        // ========== SNAPSHOT ==========

        history.then(CommandManager.literal("snapshot")
            .executes(ctx -> HistorySnapshotHandler.executeSnapshot(ctx, "default"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> HistorySnapshotHandler.executeSnapshot(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        history.then(CommandManager.literal("restore")
            .executes(ctx -> HistorySnapshotHandler.executeRestore(ctx, null))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                    if (p != null) {
                        SnapshotManager.list(p.getUuidAsString())
                            .forEach(builder::suggest);
                    }
                    return builder.buildFuture();
                })
                .executes(ctx -> HistorySnapshotHandler.executeRestore(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        history.then(CommandManager.literal("snapshots")
            .executes(HistorySnapshotHandler::executeSnapshotList));

        history.then(CommandManager.literal("delsnap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "history", "delsnap"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                    if (p != null) {
                        SnapshotManager.list(p.getUuidAsString())
                            .forEach(builder::suggest);
                    }
                    return builder.buildFuture();
                })
                .executes(ctx -> HistorySnapshotHandler.executeDeleteSnapshot(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        parent.then(history);
    }
}