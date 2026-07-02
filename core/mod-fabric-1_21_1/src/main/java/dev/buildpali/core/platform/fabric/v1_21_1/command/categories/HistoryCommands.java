package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BrushHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.UnifiedHistoryService;
import dev.buildpali.core.logic.history.SnapshotManager;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.history.SnapshotManager;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;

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

        // ========== UNIFIED UNDO/REDO (smart detection) ==========

        // /bp history undo [type] [times]
        // type: auto (default), block, sel, all
        history.then(CommandManager.literal("undo")
            .executes(ctx -> executeUnified(ctx, "auto", 1))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    builder.suggest("auto").suggest("block").suggest("sel").suggest("all");
                    return builder.buildFuture();
                })
                .executes(ctx -> executeUnified(ctx, StringArgumentType.getString(ctx, "type"), 1))
                .then(CommandManager.argument("times", IntegerArgumentType.integer(1, 1000))
                    .executes(ctx -> executeUnified(ctx, StringArgumentType.getString(ctx, "type"),
                        IntegerArgumentType.getInteger(ctx, "times"))))));

        // /bp history redo [type] [times]
        history.then(CommandManager.literal("redo")
            .executes(ctx -> executeRedoUnified(ctx, "auto", 1))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    builder.suggest("auto").suggest("block").suggest("sel").suggest("all");
                    return builder.buildFuture();
                })
                .executes(ctx -> executeRedoUnified(ctx, StringArgumentType.getString(ctx, "type"), 1))
                .then(CommandManager.argument("times", IntegerArgumentType.integer(1, 1000))
                    .executes(ctx -> executeRedoUnified(ctx, StringArgumentType.getString(ctx, "type"),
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

        // ========== BRANCH (undo tree) ==========

        // /bp history branches — list available branches at current position
        history.then(CommandManager.literal("branches")
            .executes(HistoryCommands::executeListBranches));

        // /bp history branch — alias
        history.then(CommandManager.literal("branch")
            .executes(HistoryCommands::executeListBranches));

        // /bp history switch <index> — switch to branch by index
        history.then(CommandManager.literal("switch")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "history", "switch"))
            .then(CommandManager.argument("index", IntegerArgumentType.integer(0, 99))
                .executes(ctx -> executeSwitchBranch(ctx,
                        IntegerArgumentType.getInteger(ctx, "index")))));

        // ========== SNAPSHOT ==========
        // /bp history snapshot [name]   — 현재 선택 영역 스냅샷 저장
        history.then(CommandManager.literal("snapshot")
            .executes(ctx -> executeSnapshot(ctx, "default"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> executeSnapshot(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        // /bp history restore [name]    — 스냅샷 복원
        history.then(CommandManager.literal("restore")
            .executes(ctx -> executeRestore(ctx, null))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                    if (p != null) {
                        SnapshotManager.list(p.getUuidAsString())
                            .forEach(builder::suggest);
                    }
                    return builder.buildFuture();
                })
                .executes(ctx -> executeRestore(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        // /bp history snapshots         — 스냅샷 목록
        history.then(CommandManager.literal("snapshots")
            .executes(HistoryCommands::executeSnapshotList));

        // /bp history delsnap <name>    — 스냅샷 삭제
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
                .executes(ctx -> executeDeleteSnapshot(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        // Register the history category
        parent.then(history);
    }

    // ========== Unified Undo/Redo ==========

    /**
     * Unified undo that automatically detects type or uses specified type.
     * Types: "auto" (default), "block", "sel", "all"
     */
    private static int executeUnified(CommandContext<ServerCommandSource> ctx, String type, int times) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();

        if (times < 1) return 0;

        switch (type.toLowerCase()) {
            case "auto": {
                // Smart detection: try in order: sel, block
                UnifiedHistoryService.HistoryEntry.Type lastType = UnifiedHistoryService.getUndoType(playerId);
                if (lastType == UnifiedHistoryService.HistoryEntry.Type.SELECTION_CHANGE) {
                    // Last operation was selection, undo selection
                    return undoSelection(ctx, playerId, player);
                } else if (lastType == UnifiedHistoryService.HistoryEntry.Type.BLOCK_EDIT) {
                    // Last operation was block edit, undo block
                    return undoBlock(ctx, times);
                } else if (SelectionHistoryService.hasSelectionUndo(playerId)) {
                    // Fallback: try selection if available
                    return undoSelection(ctx, playerId, player);
                } else {
                    // Fallback: try block
                    return undoBlock(ctx, times);
                }
            }
            case "sel":
                return undoSelection(ctx, playerId, player);
            case "block":
                return undoBlock(ctx, times);
            case "all": {
                // Undo selection if available, then block
                int result = 0;
                if (SelectionHistoryService.hasSelectionUndo(playerId)) {
                    result = undoSelection(ctx, playerId, player);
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
    private static int executeRedoUnified(CommandContext<ServerCommandSource> ctx, String type, int times) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();

        if (times < 1) return 0;

        switch (type.toLowerCase()) {
            case "auto": {
                // Try redo in reverse order of undo
                UnifiedHistoryService.HistoryEntry.Type lastType = UnifiedHistoryService.getUndoType(playerId);
                if (lastType != null) {
                    // Redo the same type that was last undone
                    if (lastType == UnifiedHistoryService.HistoryEntry.Type.SELECTION_CHANGE) {
                        return redoSelection(ctx, playerId, player);
                    } else if (lastType == UnifiedHistoryService.HistoryEntry.Type.BLOCK_EDIT) {
                        return redoBlock(ctx, times);
                    }
                }
                // Default: try selection first if available
                if (SelectionHistoryService.hasSelectionRedo(playerId)) {
                    return redoSelection(ctx, playerId, player);
                } else {
                    return redoBlock(ctx, times);
                }
            }
            case "sel":
                return redoSelection(ctx, playerId, player);
            case "block":
                return redoBlock(ctx, times);
            case "all": {
                // Redo selection if available, then block
                int result = 0;
                if (SelectionHistoryService.hasSelectionRedo(playerId)) {
                    result = redoSelection(ctx, playerId, player);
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

    private static int undoBlock(CommandContext<ServerCommandSource> ctx, int times) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "undo " + times);
    }

    private static int redoBlock(CommandContext<ServerCommandSource> ctx, int times) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "redo " + times);
    }

    private static int undoSelection(CommandContext<ServerCommandSource> ctx, String playerId, ServerPlayerEntity player) {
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

    private static int redoSelection(CommandContext<ServerCommandSource> ctx, String playerId, ServerPlayerEntity player) {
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

    // ========== Branch / Undo Tree ==========

    private static int executeListBranches(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        dev.buildpali.api.history.HistoryService histSvc = dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices.getHistoryService();
        if (!(histSvc instanceof dev.buildpali.api.history.BranchHistoryService branchSvc)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", "Branching history not available"), false);
            return 0;
        }
        java.util.List<dev.buildpali.api.history.BranchHistoryService.BranchInfo> branches = branchSvc.getBranches(playerId);
        if (branches.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.info", "message", "No branches — undo then make a new edit to create one"), false);
            return 1;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.info", "message",
                "Branches from current position (" + branches.size() + "):"), false);
        for (dev.buildpali.api.history.BranchHistoryService.BranchInfo b : branches) {
            player.sendMessage(net.minecraft.text.Text.literal("  " + b.toString()), false);
        }
        player.sendMessage(net.minecraft.text.Text.literal("  Use /bp history switch <index> to follow a branch"), false);
        return 1;
    }

    private static int executeSwitchBranch(CommandContext<ServerCommandSource> ctx, int index) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        dev.buildpali.api.history.HistoryService histSvc = dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices.getHistoryService();
        if (!(histSvc instanceof dev.buildpali.api.history.BranchHistoryService branchSvc)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", "Branching history not available"), false);
            return 0;
        }
        if (branchSvc.switchBranch(playerId, index)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.info", "message",
                    "Switched to branch " + index + ". Use /bp history redo to follow it."), false);
            return 1;
        } else {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message",
                    "Branch " + index + " not found. Use /bp history branches to list options."), false);
            return 0;
        }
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

    // ========== Snapshot ==========

    /**
     * /bp history snapshot [name]
     * Captures all blocks in the current selection and stores them under {@code name}.
     */
    private static int executeSnapshot(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();

        SelectionService sel =
            BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r선택 영역이 없습니다. /bp sel wand 로 선택 후 사용하세요."), false);
            return 0;
        }

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();

        java.util.Map<BlockPos3i, String> blocks = new java.util.LinkedHashMap<>();
        for (int x = min.getX(); x <= max.getX(); x++)
            for (int y = min.getY(); y <= max.getY(); y++)
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    net.minecraft.util.math.BlockPos bp = new net.minecraft.util.math.BlockPos(x, y, z);
                    net.minecraft.block.BlockState state = world.getBlockState(bp);
                    String id = net.minecraft.registry.Registries.BLOCK
                        .getId(state.getBlock()).toString();
                    blocks.put(new BlockPos3i(x, y, z), id);
                }

        int count = SnapshotManager.save(playerId, name, blocks);
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r스냅샷 §e'" + name + "'§r 저장 완료: §b" + count + "§r 블록."), false);
        return 1;
    }

    /**
     * /bp history restore [name]
     * Restores all blocks from the snapshot back to the world.
     */
    private static int executeRestore(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();

        String resolvedName = name != null ? name : SnapshotManager.latestName(playerId);
        if (resolvedName == null) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r저장된 스냅샷이 없습니다."), false);
            return 0;
        }

        SnapshotManager.SnapshotData snap = SnapshotManager.get(playerId, resolvedName);
        if (snap == null) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r스냅샷 §e'" + resolvedName + "'§r 을 찾을 수 없습니다."), false);
            return 0;
        }

        net.minecraft.server.world.ServerWorld world = player.getServerWorld();
        int restored = 0;
        for (java.util.Map.Entry<BlockPos3i, String> e : snap.blocks.entrySet()) {
            BlockPos3i p = e.getKey();
            net.minecraft.util.math.BlockPos bp = new net.minecraft.util.math.BlockPos(
                p.getX(), p.getY(), p.getZ());
            if (!world.isInBuildLimit(bp)) continue;
            try {
                String id = e.getValue().contains(":") ? e.getValue() : "minecraft:" + e.getValue();
                net.minecraft.util.Identifier ident = net.minecraft.util.Identifier.of(id);
                net.minecraft.block.Block block =
                    net.minecraft.registry.Registries.BLOCK.getOrEmpty(ident).orElse(null);
                if (block != null) {
                    world.setBlockState(bp, block.getDefaultState());
                    restored++;
                }
            } catch (Exception ex) { /* skip unknown blocks */ }
        }

        final int r = restored;
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r스냅샷 §e'" + resolvedName + "'§r 복원 완료: §b" + r + "§r 블록"
            + " §7(저장 시각: " + snap.formattedTime() + ")"), false);
        return 1;
    }

    /** /bp history snapshots — list all named snapshots */
    private static int executeSnapshotList(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        java.util.List<String> snaps = SnapshotManager.list(player.getUuidAsString());
        if (snaps.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§e[BuildPali] §r저장된 스냅샷이 없습니다."), false);
            return 1;
        }
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r스냅샷 목록 (" + snaps.size() + "개):"), false);
        for (String s : snaps) {
            SnapshotManager.SnapshotData sd =
                SnapshotManager.get(player.getUuidAsString(), s);
            String size = sd != null ? String.valueOf(sd.size()) : "?";
            player.sendMessage(net.minecraft.text.Text.literal(
                "  §e" + s + " §7— §b" + size + "§7 블록"), false);
        }
        return 1;
    }

    /** /bp history delsnap <name> */
    private static int executeDeleteSnapshot(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        boolean removed = SnapshotManager.delete(player.getUuidAsString(), name);
        if (!removed) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r스냅샷 §e'" + name + "'§r 을 찾을 수 없습니다."), false);
            return 0;
        }
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r스냅샷 §e'" + name + "'§r 삭제 완료."), false);
        return 1;
    }
}


