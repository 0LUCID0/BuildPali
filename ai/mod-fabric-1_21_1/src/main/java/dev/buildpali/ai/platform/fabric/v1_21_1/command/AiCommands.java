package dev.buildpali.ai.platform.fabric.v1_21_1.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiConfig;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiResponse;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiSession;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import dev.buildpali.api.platform.PermissionUtil;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * /bp ai commands (chat + generate) with preview/confirmation.
 */
public final class AiCommands {
    private AiCommands() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> ai = CommandManager.literal("ai")
            .requires(source -> PermissionUtil.hasPermission(source, "buildpali.ai", 2))
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() -> Text.literal("[AI] /bp ai <chat|generate|approve|reject|reset|status|reload>"), false);
                return Command.SINGLE_SUCCESS;
            });

        ai.then(CommandManager.literal("status")
            .executes(AiCommands::executeStatus));

        ai.then(CommandManager.literal("reload")
            .executes(ctx -> {
                getRuntime().reload();
                ctx.getSource().sendFeedback(() -> Text.literal("[AI] Reloaded config."), false);
                return Command.SINGLE_SUCCESS;
            }));

        ai.then(CommandManager.literal("reset")
            .executes(ctx -> {
                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                getRuntime().resetSession(player.getUuidAsString());
                ctx.getSource().sendFeedback(() -> Text.literal("[AI] Session cleared."), false);
                return Command.SINGLE_SUCCESS;
            }));

        ai.then(CommandManager.literal("approve")
            .executes(AiCommands::executeApprove));

        ai.then(CommandManager.literal("reject")
            .executes(ctx -> {
                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                getRuntime().setPending(player.getUuidAsString(), List.of());
                ctx.getSource().sendFeedback(() -> Text.literal("[AI] Pending commands discarded."), false);
                return Command.SINGLE_SUCCESS;
            }));

        ai.then(CommandManager.literal("generate")
            .then(CommandManager.argument("prompt", StringArgumentType.greedyString())
                .executes(ctx -> executeGenerate(ctx, StringArgumentType.getString(ctx, "prompt")))));

        ai.then(CommandManager.literal("chat")
            .then(CommandManager.argument("message", StringArgumentType.greedyString())
                .executes(ctx -> executeChat(ctx, StringArgumentType.getString(ctx, "message")))));

        // Attach under /bp (existing from core)
        CommandNode<ServerCommandSource> bpNode = dispatcher.getRoot().getChild("bp");
        if (bpNode != null) {
            bpNode.addChild(ai.build());
        } else {
            dispatcher.register(CommandManager.literal("bp").then(ai));
        }
    }

    private static int executeStatus(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx) {
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();
        ServerCommandSource src = ctx.getSource();
        int pending = 0;
        ServerPlayerEntity player = src.getPlayer();
        if (player != null) {
            List<String> cmds = rt.peekPending(player.getUuidAsString());
            pending = cmds == null ? 0 : cmds.size();
        }
        final int pendingCount = pending;
        src.sendFeedback(() -> Text.literal(String.format(
            "[AI] model=%s autoExecute=%s apiKey=%s pending=%d",
            cfg.getModel(),
            cfg.isAutoExecute(),
            cfg.hasApiKey() ? "set" : "missing",
            pendingCount)), false);
        src.sendFeedback(() -> Text.literal("[AI] Config: " + rt.getLoader().getConfigPath()), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeApprove(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        AiRuntime rt = getRuntime();
        List<String> cmds = rt.consumePending(player.getUuidAsString());
        if (cmds == null || cmds.isEmpty()) {
            source.sendFeedback(() -> Text.literal("[AI] No pending commands to run."), false);
            return 0;
        }
        runCommands(source, cmds);
        source.sendFeedback(() -> Text.literal("[AI] Executed " + cmds.size() + " commands."), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeGenerate(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String prompt) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        if (!cfg.hasApiKey()) {
            source.sendError(Text.literal("[AI] OpenAI API key missing. Set openAiApiKey in " + rt.getLoader().getConfigPath()));
            return 0;
        }

        AiSession session = rt.getSession(player.getUuidAsString());
        session.clear();
        session.addUserMessage(prompt);

        String context = buildContext(source);
        source.sendFeedback(() -> Text.literal("[AI] Generating commands (preview)..."), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                AiResponse res = rt.getService().chat(cfg, session.snapshot(), prompt, context);
                session.addAssistantMessage(res.rawMessage());
                List<String> cmds = res.commands();

                server.execute(() -> handleAiResponse(source, cmds, res.rawMessage(), cfg.isAutoExecute(), player.getUuidAsString()));
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.literal("[AI] Failed: " + e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    private static int executeChat(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String message) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        if (!cfg.hasApiKey()) {
            source.sendError(Text.literal("[AI] OpenAI API key missing. Set openAiApiKey in " + rt.getLoader().getConfigPath()));
            return 0;
        }

        AiSession session = rt.getSession(player.getUuidAsString());
        session.addUserMessage(message);

        String context = buildContext(source);
        source.sendFeedback(() -> Text.literal("[AI] Chatting (preview)..."), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                AiResponse res = rt.getService().chat(cfg, session.snapshot(), message, context);
                session.addAssistantMessage(res.rawMessage());
                List<String> cmds = res.commands();

                server.execute(() -> handleAiResponse(source, cmds, res.rawMessage(), cfg.isAutoExecute(), player.getUuidAsString()));
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.literal("[AI] Failed: " + e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    private static void handleAiResponse(ServerCommandSource source, List<String> cmds, String raw, boolean autoExecute, String playerId) {
        AiRuntime rt = getRuntime();
        if (cmds == null || cmds.isEmpty()) {
            source.sendFeedback(() -> Text.literal("[AI] No runnable commands. Response: " + raw), false);
            rt.setPending(playerId, List.of());
            return;
        }

        rt.setPending(playerId, cmds);
        source.sendFeedback(() -> Text.literal("[AI] Preview:"), false);
        for (String c : cmds) {
            source.sendFeedback(() -> Text.literal(" - /" + c), false);
        }
        if (autoExecute) {
            runCommands(source, cmds);
            rt.setPending(playerId, List.of());
            source.sendFeedback(() -> Text.literal("[AI] Auto-executed."), false);
        } else {
            source.sendFeedback(() -> Text.literal("[AI] Use /bp ai approve to run, /bp ai reject to discard."), false);
        }
    }

    private static void runCommands(ServerCommandSource source, List<String> commands) {
        var mgr = source.getServer().getCommandManager();
        for (String cmd : commands) {
            String withSlash = cmd.startsWith("/") ? cmd : "/" + cmd;
            try {
                mgr.executeWithPrefix(source, withSlash);
            } catch (Exception e) {
                source.sendError(Text.literal("[AI] Failed to run '" + cmd + "': " + e.getMessage()));
            }
        }
    }

    private static String buildContext(ServerCommandSource source) {
        try {
            ServerPlayerEntity player = source.getPlayer();
            StringBuilder ctx = new StringBuilder();
            if (player != null) {
                ctx.append("player ").append(player.getName().getString())
                    .append(" pos=").append(player.getBlockPos().toShortString()).append("; ");
            }
            ctx.append("selection: unknown (core not referenced)");
            return ctx.toString();
        } catch (Exception e) {
            return "selection: unknown";
        }
    }

    private static AiRuntime getRuntime() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    // permission check delegated to shared PermissionUtil
}
