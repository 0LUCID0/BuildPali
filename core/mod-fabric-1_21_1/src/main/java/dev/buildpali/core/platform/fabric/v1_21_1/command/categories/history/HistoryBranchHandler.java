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
     * /bp history branch list
     */
    public static int executeListBranches(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        HistoryService histSvc = CommandServices.getHistoryService();
        if (!(histSvc instanceof BranchHistoryService branchSvc)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.history.branch.unavailable")), false);
            return 0;
        }
        List<BranchInfo> branches = branchSvc.getBranches(playerId);
        if (branches.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.info", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.history.branch.none")), false);
            return 1;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.info", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.history.branch.header", "count", branches.size())), false);
        for (BranchInfo b : branches) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.branch.entry", "index", b.index, "count", b.size, "summary", b.summary), false);
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.branch_hint"), false);
        return 1;
    }

    /**
     * /bp history branch use <index>
     */
    public static int executeSwitchBranch(CommandContext<ServerCommandSource> ctx, int index) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        HistoryService histSvc = CommandServices.getHistoryService();
        if (!(histSvc instanceof BranchHistoryService branchSvc)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.history.branch.unavailable")), false);
            return 0;
        }
        if (branchSvc.switchBranch(playerId, index)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.info", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.history.branch.switched", "index", index)), false);
            return 1;
        } else {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message",
                    BuildPaliCoreFabricMod.getLocalizedString("msg.history.branch.not_found", "index", index)), false);
            return 0;
        }
    }
}