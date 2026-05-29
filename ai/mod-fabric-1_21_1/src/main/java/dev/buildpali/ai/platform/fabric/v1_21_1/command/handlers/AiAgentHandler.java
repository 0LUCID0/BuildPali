package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.*;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommands;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiCommandRunner;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiContextSupport;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * /bp ai 의 핵심 에이전트 핸들러.
 *
 * <p>이전 완료 (6개): {@link #status}, {@link #approve}, {@link #chat},
 * {@link #agent}, {@link #select}, {@link #agentWithPrompt}.
 *
 * <p>잔존 의존성:
 * <ul>
 *   <li>{@link AiCommands#buildContext} — {@code analyzeStructure}/{@code StructureInfo}
 *       의존으로 {@code AiCommands}에 잔류 (향후 {@code AiStructureSupport} 신설 시 이전).</li>
 *   <li>{@link AiCommands#extractGoalFromPrompt} / {@link AiCommands#executePlanLargeDirectly}
 *       — {@code AiPlanHandler} 신설 시 그쪽으로 이전 예정.</li>
 * </ul>
 */
public final class AiAgentHandler {
    private static final Logger LOG = LoggerFactory.getLogger(AiAgentHandler.class);

    private AiAgentHandler() {}

    private static AiRuntime rt() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    public static int status(CommandContext<ServerCommandSource> ctx) {
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();
        ServerCommandSource src = ctx.getSource();

        int pending = 0;
        ServerPlayerEntity player = src.getPlayer();
        if (player != null) {
            List<String> cmds = r.peekPending(player.getUuidAsString());
            pending = cmds == null ? 0 : cmds.size();
        }
        final int pendingCount = pending;

        String aiMode = cfg.isUseLocalLlm() ? "로컬 LLM" : "OpenAI";
        String modelName = cfg.isUseLocalLlm() ? cfg.getLocalLlmModel() : cfg.getModel();
        String apiStatus = cfg.isUseLocalLlm()
                ? cfg.getLocalLlmUrl()
                : (cfg.hasApiKey() ? "✓ 설정됨" : "✗ 미설정");

        src.sendFeedback(() -> Text.literal("§6═══════════════════════════════════"), false);
        src.sendFeedback(() -> Text.literal("§6[AI] BuildPali AI 상태"), false);
        src.sendFeedback(() -> Text.literal("§6═══════════════════════════════════"), false);

        src.sendFeedback(() -> Text.literal("§e[모델 설정]"), false);
        src.sendFeedback(() -> Text.literal("  모드: §f" + aiMode), false);
        src.sendFeedback(() -> Text.literal("  모델: §f" + modelName), false);
        if (cfg.isUseLocalLlm()) {
            src.sendFeedback(() -> Text.literal("  URL: §f" + cfg.getLocalLlmUrl()), false);
        } else {
            src.sendFeedback(() -> Text.literal("  API 키: §f" + apiStatus), false);
        }

        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.literal("§e[생성 설정]"), false);
        src.sendFeedback(() -> Text.literal("  Temperature: §f" + cfg.getTemperature() +
                " §7(" + (cfg.getTemperature() < 0.3 ? "정확" : cfg.getTemperature() < 0.7 ? "균형" : "창의적") + ")"), false);
        src.sendFeedback(() -> Text.literal("  Max Tokens: §f" + cfg.getMaxTokens() +
                " §7(" + (cfg.getMaxTokens() < 512 ? "작음" : cfg.getMaxTokens() < 1024 ? "중간" : cfg.getMaxTokens() < 2048 ? "큼" : "매우 큼") + ")"), false);

        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.literal("§e[지능 기능]"), false);
        src.sendFeedback(() -> Text.literal("  Chain of Thought: " +
                (cfg.isEnableChainOfThought() ? "§a✓ 활성화" : "§7✗ 비활성화")), false);
        src.sendFeedback(() -> Text.literal("  Few-Shot Learning: " +
                (cfg.isEnableFewShot() ? "§a✓ 활성화" : "§7✗ 비활성화")), false);

        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.literal("§e[실행 설정]"), false);
        src.sendFeedback(() -> Text.literal("  자동 실행: " +
                (cfg.isAutoExecute() ? "§a✓ ON" : "§7✗ OFF")), false);
        src.sendFeedback(() -> Text.literal("  대기 중인 명령어: §f" + pendingCount + "개"), false);

        if (cfg.isUseLocalLlm()) {
            src.sendFeedback(() -> Text.literal(""), false);
            src.sendFeedback(() -> Text.literal("§e[캐시 설정]"), false);
            src.sendFeedback(() -> Text.literal("  모델 목록 캐시 TTL: §f" + cfg.getLocalModelsCacheTtlSeconds() + "초"), false);
        }

        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.literal("§7설정 파일: " + r.getLoader().getConfigPath()), false);
        src.sendFeedback(() -> Text.literal("§7변경: /bp ai config <설정> <값>"), false);
        src.sendFeedback(() -> Text.literal("§6═══════════════════════════════════"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int approve(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        AiRuntime r = rt();
        List<String> cmds = r.consumePending(player.getUuidAsString());
        if (cmds == null || cmds.isEmpty()) {
            source.sendFeedback(() -> Text.literal("[AI] No pending commands to run."), false);
            return 0;
        }
        AiContextSupport.runCommands(source, cmds, player.getUuidAsString());
        source.sendFeedback(() -> Text.literal("[AI] Executed " + cmds.size() + " commands."), false);
        return Command.SINGLE_SUCCESS;
    }

    /**
     * /bp ai chat 핸들러 — 단순 대화 모드 (명령 실행 없음).
     */
    public static int chat(CommandContext<ServerCommandSource> ctx, String message) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();

        if (!cfg.hasApiKey()) {
            String msg = cfg.isUseLocalLlm()
                    ? "[AI] 로컬 LLM이 실행 중이 아닙니다. Ollama나 LM Studio를 시작하세요. (설정: " + r.getLoader().getConfigPath() + ")"
                    : "[AI] OpenAI API 키가 필요합니다. openAiApiKey를 설정하거나 useLocalLlm을 true로 변경하세요: " + r.getLoader().getConfigPath();
            source.sendError(Text.literal(msg));
            return 0;
        }

        AiSession session = r.getSession(player.getUuidAsString());
        session.addUserMessage(message);

        // buildContext는 AiContextSupport로 이전 완료 (Phase 8).
        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);
        source.sendFeedback(() -> Text.literal("[AI] 채팅 중 (미리보기)..."), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                AiResponse res = r.getService().chatConversation(cfg, session.snapshot(), message, context, localeCode);
                session.addAssistantMessage(res.rawMessage());

                server.execute(() -> AiContextSupport.handleChatResponse(source, res.rawMessage()));
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.literal("[AI] 실패: " + e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    /**
     * /bp ai agent — 모호성 검사 + 제안 또는 즉시 실행.
     */
    public static int agent(CommandContext<ServerCommandSource> ctx, String prompt) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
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
                player.sendMessage(Text.literal(line), false);
            }
            return Command.SINGLE_SUCCESS;
        }

        ClarificationManager.clearSuggestions(playerId);
        return agentWithPrompt(ctx, prompt);
    }

    /**
     * /bp ai select — 제안 중 선택.
     */
    public static int select(CommandContext<ServerCommandSource> ctx, int choice) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        String playerId = player.getUuidAsString();

        if (!ClarificationManager.hasPendingSuggestions(playerId)) {
            source.sendError(Text.literal("[AI] 선택할 제안이 없습니다. 먼저 /bp ai agent <프롬프트>를 사용하세요."));
            return 0;
        }

        PromptClarification.Suggestion suggestion = ClarificationManager.getSuggestion(playerId, choice);
        if (suggestion == null) {
            source.sendError(Text.literal("[AI] 잘못된 선택입니다. 1, 2, 또는 3을 선택하세요."));
            return 0;
        }

        ClarificationManager.clearSuggestions(playerId);
        player.sendMessage(Text.literal("§a[AI] 선택: " + suggestion.getTitle()), false);
        player.sendMessage(Text.literal("§7[AI] " + suggestion.getDescription()), false);

        String refinedPrompt = suggestion.getRefinedPrompt();
        if (refinedPrompt.startsWith("[대규모 계획]")) {
            String cleanPrompt = refinedPrompt.substring("[대규모 계획]".length()).trim();
            String goal = AiPlanHandler.extractGoalFromPrompt(cleanPrompt);
            player.sendMessage(Text.literal("§b[AI] 대규모 건축 계획을 생성 중입니다..."), false);
            return AiPlanHandler.executeLargeDirectly(ctx, goal);
        }

        return agentWithPrompt(ctx, refinedPrompt);
    }

    /**
     * 모호성 검사를 우회하고 AI 에이전트에게 프롬프트를 직접 전달.
     * 사이드 이펙트:
     *  - 세션 클리어 후 user message 추가
     *  - 앵커(기준 좌표) 자동 결정 + 구조물 유형(공중/지상)에 따른 보정 + AiContextSupport에 String으로 저장
     *  - LLM 응답에서 추출한 명령들을 {@link AiCommandRunner#executeCommandsSequentially} 로 순차 실행
     */
    public static int agentWithPrompt(CommandContext<ServerCommandSource> ctx, String prompt) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        String playerId = player.getUuidAsString();
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();

        if (!cfg.hasApiKey()) {
            String msg = cfg.isUseLocalLlm()
                    ? "[AI] 로컬 LLM이 실행 중이 아닙니다. Ollama나 LM Studio를 시작하세요. (설정: " + r.getLoader().getConfigPath() + ")"
                    : "[AI] OpenAI API 키가 필요합니다. openAiApiKey를 설정하거나 useLocalLlm을 true로 변경하세요: " + r.getLoader().getConfigPath();
            source.sendError(Text.literal(msg));
            return 0;
        }

        AiSession session = r.getSession(playerId);
        session.clear();
        session.addUserMessage(prompt);

        // buildContext는 AiContextSupport로 이전 완료 (Phase 8).
        String context = AiContextSupport.buildContext(source);

        // AI에게 메시지를 보내기 전에 현재 위치를 기준 좌표로 저장
        int[] resolvedAnchor = AiContextSupport.resolveAnchor(source);
        if (resolvedAnchor != null) {
            boolean shouldBeAerial = AiContextSupport.isAerialStructure(prompt);
            final int[] initialAnchor = AiContextSupport.adjustAnchorForStructureType(source, resolvedAnchor, shouldBeAerial, prompt);

            String anchorString = initialAnchor[0] + "," + initialAnchor[1] + "," + initialAnchor[2];
            AiContextSupport.initialAnchorStrings.put(playerId, anchorString);
            LOG.debug("Initial anchor stored for player {}: {}", playerId, anchorString);
            source.sendFeedback(() -> Text.literal(String.format(
                "[AI] 기준 좌표 설정: X=%d, Y=%d, Z=%d",
                initialAnchor[0], initialAnchor[1], initialAnchor[2])), false);
        } else {
            LOG.warn("Failed to resolve initial anchor for player {}", playerId);
        }

        source.sendFeedback(() -> Text.literal("[AI] 에이전트가 건축 계획을 세우는 중..."), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                AiResponse res = r.getService().chat(cfg, session.snapshot(), prompt, context);
                session.addAssistantMessage(res.rawMessage());
                List<String> cmds = res.commands();

                server.execute(() -> {
                    if (cmds == null || cmds.isEmpty()) {
                        source.sendFeedback(() -> Text.literal("[AI] 실행할 명령어가 없습니다."), false);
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
                server.execute(() -> source.sendError(Text.literal("[AI] 실패: " + e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }
}

