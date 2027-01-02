package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService;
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

        int undoCount = UnifiedHistoryService.selectionChanges(playerId, false);
        int redoCount = UnifiedHistoryService.selectionChanges(playerId, true);

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.sel.info",
            "undo", String.valueOf(undoCount), "redo", String.valueOf(redoCount)), false);
        return 1;
    }

    public static int executeSelHistoryClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        UnifiedHistoryService.clear(playerId, UnifiedHistoryService.Type.SELECTION_CHANGE);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.sel.cleared"), false);
        return 1;
    }

    /** Takes back the player's newest selection change, or with {@code redo} does the one undone last again. */
    public static int moveSelection(ServerPlayerEntity player, boolean redo) {
        boolean moved = UnifiedHistoryService.moveSelection(player.getUuidAsString(), redo);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel." + (redo ? "redo" : "undo") + (moved ? ".success" : ".none")), false);
        return moved ? 1 : 0;
    }
}
