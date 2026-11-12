package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushHistoryService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Handles brush history inspection, undo, redo, and clearing.
 */
public final class BrushHistoryHandler {
    private BrushHistoryHandler() {}

    public static int executeBrushHistoryInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        int undoCount = BrushHistoryService.getUndoCount(playerId);
        int redoCount = BrushHistoryService.getRedoCount(playerId);

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.brush.info",
            "undo", String.valueOf(undoCount), "redo", String.valueOf(redoCount)), false);
        return 1;
    }

    public static int executeBrushHistoryUndo(CommandContext<ServerCommandSource> ctx) {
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

    public static int executeBrushHistoryRedo(CommandContext<ServerCommandSource> ctx) {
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

    public static int executeBrushHistoryClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        BrushHistoryService.clearHistory(playerId);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.brush.history.cleared"), false);
        return 1;
    }
}