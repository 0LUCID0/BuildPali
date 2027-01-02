package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiErrorText;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.platform.PermissionUtil;
import dev.buildpali.ai.logic.mcp.AccessKeys;
import dev.buildpali.ai.logic.mcp.AccessLevel;
import dev.buildpali.ai.logic.mcp.EditProposal;
import dev.buildpali.ai.logic.mcp.McpServerConfig;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.mcp.FabricMcpService;
import dev.buildpali.ai.platform.fabric.v1_21_1.mcp.FabricMcpService.ProposalActionResult;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /bp ai mcp ...}: turning the local connection on, letting outside programs in with a key and a level, and
 * deciding on what they propose. Each player sees and decides only for their own programs.
 *
 * <p>Parts: command tree (attach) · keys and undo (withKeys ...) · server state · proposals · trace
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
                .then(CommandManager.literal("key")
                        .executes(AiMcpHandler::executeKeyList)
                        .then(CommandManager.literal("list").executes(AiMcpHandler::executeKeyList))
                        .then(CommandManager.literal("add")
                                .then(CommandManager.argument("name", StringArgumentType.word())
                                        .executes(ctx -> executeKeyAdd(ctx, AccessLevel.PROPOSE.word()))
                                        .then(level().executes(ctx -> executeKeyAdd(
                                                ctx, StringArgumentType.getString(ctx, "level"))))))
                        .then(CommandManager.literal("level")
                                .then(program().then(level().executes(AiMcpHandler::executeKeyLevel))))
                        .then(CommandManager.literal("remove")
                                .then(program().executes(AiMcpHandler::executeKeyRemove))))
                .then(CommandManager.literal("undo")
                        .requires(source -> PermissionUtil.hasPermission(source, "buildpali.history", 2))
                        .then(program()
                                .executes(ctx -> executeUndo(ctx, 1))
                                .then(CommandManager.argument("times", IntegerArgumentType.integer(1, 100))
                                        .executes(ctx -> executeUndo(ctx, IntegerArgumentType.getInteger(ctx, "times"))))))
                .then(CommandManager.literal("proposals").executes(AiMcpHandler::executeProposals))
                .then(CommandManager.literal("approve")
                        .requires(source -> PermissionUtil.hasPermission(source, "buildpali.edit", 2))   // it writes the blocks
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> {
                                    suggestProposalIds(c.getSource(), b);
                                    return b.buildFuture();
                                })
                                .executes(ctx -> executeApprove(
                                        ctx, StringArgumentType.getString(ctx, "id")))))
                .then(CommandManager.literal("apply")
                        .requires(source -> PermissionUtil.hasPermission(source, "buildpali.edit", 2))   // it writes the blocks
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> {
                                    suggestProposalIds(c.getSource(), b);
                                    return b.buildFuture();
                                })
                                .executes(ctx -> executeApply(
                                        ctx, StringArgumentType.getString(ctx, "id")))))
                .then(CommandManager.literal("reject")
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> {
                                    suggestProposalIds(c.getSource(), b);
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

    private static RequiredArgumentBuilder<ServerCommandSource, String> level() {
        return CommandManager.argument("level", StringArgumentType.word()).suggests((c, b) -> {
            for (AccessLevel l : AccessLevel.values()) b.suggest(l.word(), LocalizationService.translated("ai.mcp.level." + l.word()));
            return b.buildFuture();
        });
    }

    private static RequiredArgumentBuilder<ServerCommandSource, String> program() {
        return CommandManager.argument("name", StringArgumentType.word()).suggests((c, b) -> {
            FabricMcpService svc = getService();
            UUID owner = asker(c.getSource());
            if (svc == null || owner == null) return b.buildFuture();
            try {
                for (AccessKeys.Entry e : svc.keysOf(owner)) b.suggest(e.program());
            } catch (IOException e) {
                // the command itself says why
            }
            return b.buildFuture();
        });
    }

    private static UUID asker(ServerCommandSource source) {
        return source.getPlayer() == null ? null : source.getPlayer().getUuid();
    }

    /** What a key command does with the service and the player who gives it. */
    private interface KeyAction {
        int run(FabricMcpService service, ServerPlayerEntity owner) throws IOException;
    }

    private static int withKeys(CommandContext<ServerCommandSource> ctx, KeyAction action) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        ServerPlayerEntity owner = src.getPlayer();
        if (svc == null || owner == null) {
            src.sendError(LocalizationService.translated(svc == null ? "ai.mcp.unavailable" : "ai.mcp.key.player_only"));
            return 0;
        }
        try {
            return action.run(svc, owner);
        } catch (IOException e) {
            src.sendError(LocalizationService.translated("ai.mcp.key.file_error", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    /** The named program of the player, or null after saying there is none. */
    private static AccessKeys.Entry named(CommandContext<ServerCommandSource> ctx, FabricMcpService svc, ServerPlayerEntity owner)
            throws IOException {
        String name = StringArgumentType.getString(ctx, "name");
        AccessKeys.Entry e = svc.keyOf(owner.getUuid(), name);
        if (e == null) ctx.getSource().sendError(LocalizationService.translated("ai.mcp.key.unknown", name));
        return e;
    }

    private static AccessLevel levelNamed(CommandContext<ServerCommandSource> ctx, String word) {
        AccessLevel level = AccessLevel.of(word);
        if (level == null) ctx.getSource().sendError(LocalizationService.translated("ai.mcp.key.bad_level", word));
        return level;
    }

    private static int executeKeyAdd(CommandContext<ServerCommandSource> ctx, String word) {
        return withKeys(ctx, (svc, owner) -> {
            String name = StringArgumentType.getString(ctx, "name");
            AccessLevel level = levelNamed(ctx, word);
            if (level == null) return 0;
            if (!AccessKeys.isName(name)) {
                ctx.getSource().sendError(LocalizationService.translated("ai.mcp.key.bad_name", name));
                return 0;
            }
            AccessKeys.Created made = svc.addKey(owner.getUuid(), owner.getGameProfile().getName(), name, level);
            if (made == null) {
                ctx.getSource().sendError(LocalizationService.translated("ai.mcp.key.not_added", name, String.valueOf(AccessKeys.MAX_PER_OWNER)));
                return 0;
            }
            // to the player alone, never to the other operators or the server's log
            owner.sendMessage(LocalizationService.translated("ai.mcp.key.added", made.entry.name(), LocalizationService.translated("ai.mcp.level." + level.word()),
                Text.literal(made.key).styled(st -> st.withColor(Formatting.YELLOW)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, made.key))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, LocalizationService.translated("ai.mcp.key.copy"))))), false);
            return Command.SINGLE_SUCCESS;
        });
    }

    private static int executeKeyList(CommandContext<ServerCommandSource> ctx) {
        return withKeys(ctx, (svc, owner) -> {
            List<AccessKeys.Entry> mine = svc.keysOf(owner.getUuid());
            if (mine.isEmpty()) ctx.getSource().sendFeedback(() -> LocalizationService.translated("ai.mcp.key.none"), false);
            for (AccessKeys.Entry e : mine) {
                ctx.getSource().sendFeedback(() -> LocalizationService.translated("ai.mcp.key.entry", e.program(),
                    LocalizationService.translated("ai.mcp.level." + e.level().word())), false);
            }
            return Command.SINGLE_SUCCESS;
        });
    }

    private static int executeKeyLevel(CommandContext<ServerCommandSource> ctx) {
        return withKeys(ctx, (svc, owner) -> {
            AccessKeys.Entry e = named(ctx, svc, owner);
            AccessLevel level = e == null ? null : levelNamed(ctx, StringArgumentType.getString(ctx, "level"));
            if (level == null) return 0;
            svc.setLevel(e, level);
            ctx.getSource().sendFeedback(() -> LocalizationService.translated("ai.mcp.key.entry", e.program(),
                LocalizationService.translated("ai.mcp.level." + level.word())), false);
            return Command.SINGLE_SUCCESS;
        });
    }

    private static int executeKeyRemove(CommandContext<ServerCommandSource> ctx) {
        return withKeys(ctx, (svc, owner) -> {
            AccessKeys.Entry e = named(ctx, svc, owner);
            if (e == null) return 0;
            svc.removeKey(e);
            ctx.getSource().sendFeedback(() -> LocalizationService.translated("ai.mcp.key.removed", e.program()), false);
            return Command.SINGLE_SUCCESS;
        });
    }

    private static int executeUndo(CommandContext<ServerCommandSource> ctx, int times) {
        return withKeys(ctx, (svc, owner) -> {
            AccessKeys.Entry e = named(ctx, svc, owner);
            if (e == null) return 0;
            CompletableFuture<Integer> undo = svc.undo(e, times);
            if (undo == null) {
                ctx.getSource().sendError(LocalizationService.translated("ai.mcp.undo.busy", e.program()));
                return 0;
            }
            ServerCommandSource src = ctx.getSource();
            undo.whenComplete((undone, failure) -> src.getServer().execute(() -> {
                if (failure != null) src.sendError(AiErrorText.of(failure));
                else src.sendFeedback(() -> LocalizationService.translated("ai.mcp.undone", e.program(), String.valueOf(undone)), false);
            }));
            return Command.SINGLE_SUCCESS;
        });
    }

    private static void suggestProposalIds(ServerCommandSource source, com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        FabricMcpService svc = getService();
        if (svc == null) {
            return;
        }
        for (EditProposal proposal : svc.listProposals(asker(source))) {
            builder.suggest(proposal.getProposalId());
        }
    }

    public static int executeStatus(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(LocalizationService.translated("ai.mcp.unavailable"));
            return 0;
        }
        String stateKey = svc.isRunning() ? "ai.mcp.state.running" : "ai.mcp.state.stopped";
        src.sendFeedback(() -> LocalizationService.translated("ai.mcp.status",
                LocalizationService.translated(stateKey),
                svc.getEndpointUrl(),
                String.valueOf(svc.listProposals(asker(src)).size()),
                svc.getKeyFile().toString()), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeStart(CommandContext<ServerCommandSource> ctx, int port) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(LocalizationService.translated("ai.mcp.unavailable"));
            return 0;
        }
        if (svc.isRunning() && svc.getPort() == port) {
            src.sendFeedback(() -> LocalizationService.translated("ai.mcp.already_running", svc.getEndpointUrl()), false);
            return Command.SINGLE_SUCCESS;
        }
        try {
            svc.start(port);
            src.sendFeedback(() -> LocalizationService.translated("ai.mcp.started",
                    svc.getEndpointUrl(),
                    svc.getKeyFile().toString()), true);
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            src.sendError(LocalizationService.translated("ai.mcp.start_failed", AiErrorText.of(e)));
            return 0;
        }
    }

    public static int executeStop(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(LocalizationService.translated("ai.mcp.unavailable"));
            return 0;
        }
        if (svc.stop()) {
            src.sendFeedback(() -> LocalizationService.translated("ai.mcp.stopped"), true);
        } else {
            src.sendFeedback(() -> LocalizationService.translated("ai.mcp.already_stopped"), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    public static int executeProposals(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(LocalizationService.translated("ai.mcp.unavailable"));
            return 0;
        }
        List<EditProposal> proposals = svc.listProposals(asker(src));
        if (proposals.isEmpty()) {
            src.sendFeedback(() -> LocalizationService.translated("ai.mcp.proposals.empty"), false);
            return Command.SINGLE_SUCCESS;
        }
        src.sendFeedback(() -> LocalizationService.translated("ai.mcp.proposals.header",
                String.valueOf(proposals.size())), false);
        for (EditProposal proposal : proposals) {
            src.sendFeedback(() -> LocalizationService.translated("ai.mcp.proposals.entry",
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
            src.sendError(LocalizationService.translated("ai.mcp.unavailable"));
            return 0;
        }
        ProposalActionResult res = svc.approveProposal(asker(src), id);
        return reportProposalOutcome(src, res, "ai.mcp.approved");
    }

    public static int executeApply(CommandContext<ServerCommandSource> ctx, String id) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(LocalizationService.translated("ai.mcp.unavailable"));
            return 0;
        }
        ProposalActionResult res = svc.applyProposal(asker(src), id);
        return reportProposalOutcome(src, res, "ai.mcp.applied");
    }

    public static int executeReject(CommandContext<ServerCommandSource> ctx, String id) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(LocalizationService.translated("ai.mcp.unavailable"));
            return 0;
        }
        ProposalActionResult res = svc.discardProposal(asker(src), id);
        return reportProposalOutcome(src, res, "ai.mcp.rejected");
    }

    public static int executeTraceStatus(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(LocalizationService.translated("ai.mcp.unavailable"));
            return 0;
        }
        String stateKey = svc.isTraceEnabled() ? "ai.mcp.trace.on" : "ai.mcp.trace.off";
        src.sendFeedback(() -> LocalizationService.translated("ai.mcp.trace.status",
                LocalizationService.translated(stateKey),
                String.valueOf(svc.getTraceEntryCount()),
                svc.getTraceFile().toString()), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeTraceSet(CommandContext<ServerCommandSource> ctx, boolean enabled) {
        ServerCommandSource src = ctx.getSource();
        FabricMcpService svc = getService();
        if (svc == null) {
            src.sendError(LocalizationService.translated("ai.mcp.unavailable"));
            return 0;
        }
        svc.setTraceEnabled(enabled);
        String key = enabled ? "ai.mcp.trace.enabled" : "ai.mcp.trace.disabled";
        src.sendFeedback(() -> LocalizationService.translated(key, svc.getTraceFile().toString()), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int reportProposalOutcome(
            ServerCommandSource src, ProposalActionResult res, String successKey) {
        switch (res.getOutcome()) {
            case SUCCESS:
                src.sendFeedback(() -> LocalizationService.translated(successKey,
                        res.getProposalId(),
                        String.valueOf(res.getChangeCount())), false);
                return Command.SINGLE_SUCCESS;
            case NOT_FOUND:
                src.sendError(LocalizationService.translated("ai.mcp.proposal_not_found", res.getProposalId()));
                return 0;
            case INVALID_STATE:
                src.sendError(LocalizationService.translated("ai.mcp.proposal_invalid_state",
                        res.getProposalId(),
                        res.getStatus() != null ? res.getStatus().name() : "UNKNOWN"));
                return 0;
            case ERROR:
            default:
                src.sendError(LocalizationService.translated("ai.mcp.proposal_error",
                        res.getProposalId(),
                        String.valueOf(res.getErrorMessage())));
                return 0;
        }
    }
}
