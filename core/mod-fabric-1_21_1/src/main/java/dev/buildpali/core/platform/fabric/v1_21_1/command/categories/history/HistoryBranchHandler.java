package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.history.BranchHistoryService;
import dev.buildpali.api.history.BranchHistoryService.BranchInfo;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.List;

/**
 * Handles branch (undo tree) commands: branch listing and switching.
 */
public final class HistoryBranchHandler {
    private HistoryBranchHandler() {}

    /**
     * /bp history branches
     */
    public static int executeListBranches(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        HistoryService histSvc = CommandServices.getHistoryService();
        if (!(histSvc instanceof BranchHistoryService branchSvc)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", "Branching history not available"), false);
            return 0;
        }
        List<BranchInfo> branches = branchSvc.getBranches(playerId);
        if (branches.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.info", "message", "No branches — undo then make a new edit to create one"), false);
            return 1;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.info", "message",
                "Branches from current position (" + branches.size() + "):"), false);
        for (BranchInfo b : branches) {
            player.sendMessage(Text.literal("  " + b.toString()), false);
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.branch_hint"), false);
        return 1;
    }

    /**
     * /bp history switch <index>
     */
    public static int executeSwitchBranch(CommandContext<ServerCommandSource> ctx, int index) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        HistoryService histSvc = CommandServices.getHistoryService();
        if (!(histSvc instanceof BranchHistoryService branchSvc)) {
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
}