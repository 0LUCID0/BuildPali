package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.ToolHistoryService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Handles tool and brush history inspection, undo, redo, and clearing.
 */
public final class ToolHistoryHandler {

    private ToolHistoryHandler() {}

    public static int executeToolHistoryInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        int undoCount = ToolHistoryService.getUndoCount(playerId);
        int redoCount = ToolHistoryService.getRedoCount(playerId);

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.tool.info",
            "undo", String.valueOf(undoCount), "redo", String.valueOf(redoCount)), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeToolHistoryUndo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        ToolHistoryService.Entry entry = ToolHistoryService.undo(player.getUuidAsString());
        if (entry == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.history.undo.none"), false);
            return 0;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.history.undo.done",
            "action", entry.description()), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeToolHistoryRedo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        ToolHistoryService.Entry entry = ToolHistoryService.redo(player.getUuidAsString());
        if (entry == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.history.redo.none"), false);
            return 0;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.history.redo.done",
            "action", entry.description()), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeToolHistoryClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;

        ToolHistoryService.clearHistory(player.getUuidAsString());
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.tool.history.cleared"), false);
        return Command.SINGLE_SUCCESS;
    }
}
