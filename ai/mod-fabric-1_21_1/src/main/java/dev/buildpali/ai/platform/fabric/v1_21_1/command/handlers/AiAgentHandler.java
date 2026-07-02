package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.*;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiCommandRunner;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiContextSupport;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** /bp ai 의 핵심 에이전트 핸들러 (i18n). */
public final class AiAgentHandler {
    private static final Logger LOG = LoggerFactory.getLogger(AiAgentHandler.class);

    private AiAgentHandler() {}

    private static AiRuntime rt() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    /** status 는 {@link AiStatusHandler#executeStatus} 로 위임. */
    public static int status(CommandContext<ServerCommandSource> ctx) {
        return AiStatusHandler.executeStatus(ctx);
    }

    public static int approve(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        AiRuntime r = rt();
        List<String> cmds = r.consumePending(player.getUuidAsString());
        if (cmds == null || cmds.isEmpty()) {
            source.sendFeedback(() -> Text.translatable("ai.approve.none"), false);
            return 0;
        }
        AiContextSupport.runCommands(source, cmds, player.getUuidAsString());
        source.sendFeedback(() -> Text.translatable("ai.approve.executed", cmds.size()), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int chat(CommandContext<ServerCommandSource> ctx, String message) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();

        if (!cfg.hasApiKey()) {
            source.sendError(Text.translatable(
                    cfg.isUseLocalLlm() ? "ai.common.api_local_missing" : "ai.common.api_openai_missing",
                    r.getLoader().getConfigPath().toString()));
            return 0;
        }

        AiSession session = r.getSession(player.getUuidAsString());
        session.addUserMessage(message);

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);
        source.sendFeedback(() -> Text.translatable("ai.chat.progress"), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                AiResponse res = r.getService().chatConversation(cfg, session.snapshot(), message, context, localeCode);
                session.addAssistantMessage(res.rawMessage());

                server.execute(() -> AiContextSupport.handleChatResponse(source, res.rawMessage()));
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.translatable("ai.common.failed", e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    public static int agent(CommandContext<ServerCommandSource> ctx, String prompt) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        String playerId = player.getUuidAsString();

        if (PromptClarification.isAmbiguous(prompt)) {
            List<PromptClarification.Suggestion> suggestions = PromptClarification.generateSuggestions(prompt);
            ClarificationManager.storeSuggestions(playerId, prompt, suggestions);

            String localeCode = AiContextSupport.getPlayerLocaleCode(player);
            boolean korean = localeCode != null && localeCode.toLowerCase().startsWith("ko");
            String message = PromptClarification.formatSuggestionsMessage(suggestions, korean);

            for (String line : message.split("\n")) {
                // 이 문자열은 로케일별로 이미 준비된 PromptClarification 출력이므로 그대로 전달
                player.sendMessage(Text.literal(line), false);
            }
            return Command.SINGLE_SUCCESS;
        }

        ClarificationManager.clearSuggestions(playerId);
        return agentWithPrompt(ctx, prompt);
    }

    public static int select(CommandContext<ServerCommandSource> ctx, int choice) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        String playerId = player.getUuidAsString();

        if (!ClarificationManager.hasPendingSuggestions(playerId)) {
            source.sendError(Text.translatable("ai.select.no_suggestions"));
            return 0;
        }

        PromptClarification.Suggestion suggestion = ClarificationManager.getSuggestion(playerId, choice);
        if (suggestion == null) {
            source.sendError(Text.translatable("ai.select.invalid"));
            return 0;
        }

        ClarificationManager.clearSuggestions(playerId);
        player.sendMessage(Text.translatable("ai.select.chosen", suggestion.getTitle()), false);
        player.sendMessage(Text.translatable("ai.select.desc", suggestion.getDescription()), false);

        String refinedPrompt = suggestion.getRefinedPrompt();
        if (refinedPrompt.startsWith("[대규모 계획]")) {
            String cleanPrompt = refinedPrompt.substring("[대규모 계획]".length()).trim();
            String goal = dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiPlanHandler.extractGoalFromPrompt(cleanPrompt);
            player.sendMessage(Text.translatable("ai.select.large_plan"), false);
            return dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiPlanHandler.executeLargeDirectly(ctx, goal);
        }

        return agentWithPrompt(ctx, refinedPrompt);
    }

    public static int agentWithPrompt(CommandContext<ServerCommandSource> ctx, String prompt) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }

        String playerId = player.getUuidAsString();
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();

        if (!cfg.hasApiKey()) {
            source.sendError(Text.translatable(
                    cfg.isUseLocalLlm() ? "ai.common.api_local_missing" : "ai.common.api_openai_missing",
                    r.getLoader().getConfigPath().toString()));
            return 0;
        }

        AiSession session = r.getSession(playerId);
        session.clear();
        session.addUserMessage(prompt);

        String context = AiContextSupport.buildContext(source);

        int[] resolvedAnchor = AiContextSupport.resolveAnchor(source);
        if (resolvedAnchor != null) {
            boolean shouldBeAerial = AiContextSupport.isAerialStructure(prompt);
            final int[] initialAnchor = AiContextSupport.adjustAnchorForStructureType(source, resolvedAnchor, shouldBeAerial, prompt);

            String anchorString = initialAnchor[0] + "," + initialAnchor[1] + "," + initialAnchor[2];
            AiContextSupport.initialAnchorStrings.put(playerId, anchorString);
            LOG.debug("Initial anchor stored for player {}: {}", playerId, anchorString);
            source.sendFeedback(() -> Text.translatable("ai.agent.anchor_set",
                    initialAnchor[0], initialAnchor[1], initialAnchor[2]), false);
        } else {
            LOG.warn("Failed to resolve initial anchor for player {}", playerId);
        }

        source.sendFeedback(() -> Text.translatable("ai.agent.planning"), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                AiResponse res = r.getService().chat(cfg, session.snapshot(), prompt, context);
                session.addAssistantMessage(res.rawMessage());
                List<String> cmds = res.commands();

                server.execute(() -> {
                    if (cmds == null || cmds.isEmpty()) {
                        source.sendFeedback(() -> Text.translatable("ai.agent.no_commands"), false);
                        return;
                    }

                    AiContextSupport.sendAiChatMessage(source, res.rawMessage());

                    LOG.debug("AI agent generated {} commands", cmds.size());
                    for (int i = 0; i < cmds.size(); i++) {
                        LOG.debug("Command {}: {}", i + 1, cmds.get(i));
                    }

                    AiCommandRunner.executeCommandsSequentially(source, cmds, playerId, r, cfg.isAutoExecute());
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.translatable("ai.common.failed", e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }
}


