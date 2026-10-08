package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionHistoryService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Handles selection history inspection, undo, redo, and clearing.
 */
public final class SelectionHistoryHandler {
    private SelectionHistoryHandler() {}

    public static int executeSelHistoryInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        int undoCount = SelectionHistoryService.getUndoCount(playerId);
        int redoCount = SelectionHistoryService.getRedoCount(playerId);

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.sel.info",
            "undo", String.valueOf(undoCount), "redo", String.valueOf(redoCount)), false);
        return 1;
    }

    public static int executeSelHistoryUndo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        return undoSelection(ctx, playerId, player);
    }

    public static int executeSelHistoryRedo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        return redoSelection(ctx, playerId, player);
    }

    public static int executeSelHistoryClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionHistoryService.clearHistory(playerId);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.sel.cleared"), false);
        return 1;
    }

    public static int undoSelection(CommandContext<ServerCommandSource> ctx, String playerId, ServerPlayerEntity player) {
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

    public static int redoSelection(CommandContext<ServerCommandSource> ctx, String playerId, ServerPlayerEntity player) {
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
}