package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiErrorText;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.platform.PermissionUtil;
import dev.buildpali.ai.logic.mcp.EditProposal;
import dev.buildpali.ai.logic.mcp.McpServerConfig;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.mcp.FabricMcpService;
import dev.buildpali.ai.platform.fabric.v1_21_1.mcp.FabricMcpService.ProposalActionResult;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

import java.util.List;

/**
 * {@code /bp ai mcp ...} command handler for controlling the local MCP v1 HTTP server
 * and approving, applying, or rejecting staged edit proposals in-game.
 */
public final class AiMcpHandler {

    private AiMcpHandler() {}

    public static void attach(LiteralArgumentBuilder<ServerCommandSource> aiNode) {
        aiNode.then(CommandManager.literal("mcp")
                .executes(AiMcpHandler::executeStatus)
                .then(CommandManager.literal("status").executes(AiMcpHandler::executeStatus))
                .then(CommandManager.literal("start")
                        .requires(source -> PermissionUtil.hasPermission(source, "buildpali.config", 4))   // opens a port on the server
                        .executes(ctx -> executeStart(ctx, McpServerConfig.DEFAULT_PORT))
                        .then(CommandManager.argument("port", IntegerArgumentType.integer(1, 65535))
                                .executes(ctx -> executeStart(
                                        ctx, IntegerArgumentType.getInteger(ctx, "port")))))
                .then(CommandManager.literal("stop")
                        .requires(source -> PermissionUtil.hasPermission(source, "buildpali.config", 4))
                        .executes(AiMcpHandler::executeStop))
                .then(CommandManager.literal("proposals").executes(AiMcpHandler::executeProposals))
                .then(CommandManager.literal("approve")
                        .requires(source -> PermissionUtil.hasPermission(source, "buildpali.edit", 2))   // it writes the blocks
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> {
                                    suggestProposalIds(b);
                                    return b.buildFuture();
                                })
                                .executes(ctx -> executeApprove(
                                        ctx, StringArgumentType.getString(ctx, "id")))))
                .then(CommandManager.literal("apply")
                        .requires(source -> PermissionUtil.hasPermission(source, "buildpali.edit", 2))   // it writes the blocks
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> {
                                    suggestProposalIds(b);
                                    return b.buildFuture();
                                })
                                .executes(ctx -> executeApply(
                                        ctx, StringArgumentType.getString(ctx, "id")))))
                .then(CommandManager.literal("reject")
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> {
                                    suggestProposalIds(b);
                                    return b.buildFuture();
                                })
                                .executes(ctx -> executeReject(
                                        ctx, StringArgumentType.getString(ctx, "id")))))
                .then(CommandManager.literal("trace")
                        .requires(source -> PermissionUtil.hasPermission(source, "buildpali.config", 4))   // a log file on the server
                        .executes(AiMcpHandler::executeTraceStatus)
                        .then(CommandManager.literal("on").executes(ctx -> executeTraceSet(ctx, true)))
                        .then(CommandManager.literal("off").executes(ctx -> executeTraceSet(ctx, false)))));
    }

    private static FabricMcpService getService() {
        AiRuntime rt = BuildPaliAiFabricMod.getRuntime();
        return rt != null ? rt.getMcpService() : null;
    }

    private static void suggestProposalIds(com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        FabricMcpService svc = getService();
        if (svc == null) {
            return;
        }
        for (EditProposal proposal : svc.listProposals()) {
            builder.suggest(proposal.getProposalId());
        }
    }

    public static int executeStatus(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(Text.translatable("ai.mcp.unavailable"));
            return 0;
        }
        String stateKey = svc.isRunning() ? "ai.mcp.state.running" : "ai.mcp.state.stopped";
        src.sendFeedback(() -> Text.translatable("ai.mcp.status",
                Text.translatable(stateKey),
                svc.getEndpointUrl(),
                String.valueOf(svc.listProposals().size()),
                svc.getTokenFile().toString()), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeStart(CommandContext<ServerCommandSource> ctx, int port) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(Text.translatable("ai.mcp.unavailable"));
            return 0;
        }
        svc.setActiveWorld(src.getWorld());
        if (svc.isRunning() && svc.getPort() == port) {
            src.sendFeedback(() -> Text.translatable("ai.mcp.already_running", svc.getEndpointUrl()), false);
            return Command.SINGLE_SUCCESS;
        }
        try {
            svc.start(port);
            src.sendFeedback(() -> Text.translatable("ai.mcp.started",
                    svc.getEndpointUrl(),
                    svc.getTokenFile().toString()), true);
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            src.sendError(Text.translatable("ai.mcp.start_failed", AiErrorText.of(e)));
            return 0;
        }
    }

    public static int executeStop(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(Text.translatable("ai.mcp.unavailable"));
            return 0;
        }
        if (svc.stop()) {
            src.sendFeedback(() -> Text.translatable("ai.mcp.stopped"), true);
        } else {
            src.sendFeedback(() -> Text.translatable("ai.mcp.already_stopped"), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    public static int executeProposals(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(Text.translatable("ai.mcp.unavailable"));
            return 0;
        }
        List<EditProposal> proposals = svc.listProposals();
        if (proposals.isEmpty()) {
            src.sendFeedback(() -> Text.translatable("ai.mcp.proposals.empty"), false);
            return Command.SINGLE_SUCCESS;
        }
        src.sendFeedback(() -> Text.translatable("ai.mcp.proposals.header",
                String.valueOf(proposals.size())), false);
        for (EditProposal proposal : proposals) {
            src.sendFeedback(() -> Text.translatable("ai.mcp.proposals.entry",
                    proposal.getProposalId(),
                    proposal.getStatus().name(),
                    String.valueOf(proposal.getChangeCount()),
                    proposal.getDescription()), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    public static int executeApprove(CommandContext<ServerCommandSource> ctx, String id) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(Text.translatable("ai.mcp.unavailable"));
            return 0;
        }
        ProposalActionResult res = svc.approveProposal(id);
        return reportProposalOutcome(src, res, "ai.mcp.approved");
    }

    public static int executeApply(CommandContext<ServerCommandSource> ctx, String id) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(Text.translatable("ai.mcp.unavailable"));
            return 0;
        }
        svc.setActiveWorld(src.getWorld());
        ProposalActionResult res = svc.applyProposal(id);
        return reportProposalOutcome(src, res, "ai.mcp.applied");
    }

    public static int executeReject(CommandContext<ServerCommandSource> ctx, String id) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(Text.translatable("ai.mcp.unavailable"));
            return 0;
        }
        ProposalActionResult res = svc.discardProposal(id);
        return reportProposalOutcome(src, res, "ai.mcp.rejected");
    }

    public static int executeTraceStatus(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(Text.translatable("ai.mcp.unavailable"));
            return 0;
        }
        String stateKey = svc.isTraceEnabled() ? "ai.mcp.trace.on" : "ai.mcp.trace.off";
        src.sendFeedback(() -> Text.translatable("ai.mcp.trace.status",
                Text.translatable(stateKey),
                String.valueOf(svc.getTraceEntryCount()),
                svc.getTraceFile().toString()), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeTraceSet(CommandContext<ServerCommandSource> ctx, boolean enabled) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(Text.translatable("ai.mcp.unavailable"));
            return 0;
        }
        svc.setTraceEnabled(enabled);
        String key = enabled ? "ai.mcp.trace.enabled" : "ai.mcp.trace.disabled";
        src.sendFeedback(() -> Text.translatable(key, svc.getTraceFile().toString()), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int reportProposalOutcome(
            ServerCommandSource src, ProposalActionResult res, String successKey) {
        switch (res.getOutcome()) {
            case SUCCESS:
                src.sendFeedback(() -> Text.translatable(successKey,
                        res.getProposalId(),
                        String.valueOf(res.getChangeCount())), true);
                return Command.SINGLE_SUCCESS;
            case NOT_FOUND:
                src.sendError(Text.translatable("ai.mcp.proposal_not_found", res.getProposalId()));
                return 0;
            case INVALID_STATE:
                src.sendError(Text.translatable("ai.mcp.proposal_invalid_state",
                        res.getProposalId(),
                        res.getStatus() != null ? res.getStatus().name() : "UNKNOWN"));
                return 0;
            case ERROR:
            default:
                src.sendError(Text.translatable("ai.mcp.proposal_error",
                        res.getProposalId(),
                        String.valueOf(res.getErrorMessage())));
                return 0;
        }
    }
}
