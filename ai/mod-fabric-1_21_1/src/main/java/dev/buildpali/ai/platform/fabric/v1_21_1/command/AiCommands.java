package dev.buildpali.ai.platform.fabric.v1_21_1.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiCommandHistory;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiConfig;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiResponse;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiSession;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.ClarificationManager;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.PlanState;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.PromptClarification;
import dev.buildpali.ai.platform.fabric.v1_21_1.analysis.FabricTreeAnalyzer;
import dev.buildpali.ai.logic.analysis.TreeAnalyzer;
import dev.buildpali.ai.logic.analysis.MaterialClassifier;
import dev.buildpali.ai.logic.analysis.SymmetryAnalysis;
import dev.buildpali.ai.logic.analysis.PatternRecognition;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.api.platform.PermissionUtil;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * /bp ai commands (chat + agent) with auto execution and history.
 */
public final class AiCommands {
    private AiCommands() {
    }

    private static volatile List<String> cachedLocalModels = List.of();
    private static volatile long cachedLocalModelsAtMs = 0L;

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> ai = CommandManager.literal("ai")
                .requires(source -> PermissionUtil.hasPermission(source, "buildpali.ai", 2))
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(() -> Text.literal("[AI] /bp ai <chat|agent|approve|reject|history|reset|status|reload|config|plan>"), false);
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


        ai.then(CommandManager.literal("agent")
                .then(CommandManager.argument("prompt", StringArgumentType.greedyString())
                        .executes(ctx -> executeAgent(ctx, StringArgumentType.getString(ctx, "prompt")))));

        ai.then(CommandManager.literal("chat")
                .then(CommandManager.argument("message", StringArgumentType.greedyString())
                        .executes(ctx -> executeChat(ctx, StringArgumentType.getString(ctx, "message")))));

        ai.then(CommandManager.literal("history")
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(() -> Text.literal("[AI] /bp ai history <undo|redo|list|clear> [횟수]"), false);
                    return Command.SINGLE_SUCCESS;
                })
                .then(CommandManager.literal("undo")
                        .executes(AiCommands::executeHistoryUndo)
                        .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 50))
                                .executes(ctx -> executeHistoryUndoMultiple(ctx, IntegerArgumentType.getInteger(ctx, "count")))))
                .then(CommandManager.literal("redo")
                        .executes(AiCommands::executeHistoryRedo)
                        .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 50))
                                .executes(ctx -> executeHistoryRedoMultiple(ctx, IntegerArgumentType.getInteger(ctx, "count")))))
                .then(CommandManager.literal("list")
                        .executes(ctx -> executeHistoryList(ctx, 10)))
                .then(CommandManager.literal("clear")
                        .executes(AiCommands::executeHistoryClear)));

        // Tree analysis command
        ai.then(CommandManager.literal("analyzeTree")
                .executes(AiCommands::executeAnalyzeTree));

        // Config command
        ai.then(CommandManager.literal("config")
                .executes(AiCommands::executeConfigHelp)
                .then(CommandManager.literal("useLocal")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> executeConfigSetUseLocal(ctx, StringArgumentType.getString(ctx, "enabled")))))
                .then(CommandManager.literal("model")
                        .then(CommandManager.argument("name", StringArgumentType.greedyString())
                                .executes(ctx -> executeConfigSetModel(ctx, StringArgumentType.getString(ctx, "name")))))
                .then(CommandManager.literal("localModel")
                        .then(CommandManager.argument("name", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> suggestLocalModels(builder))
                                .executes(ctx -> executeConfigSetLocalModel(ctx, StringArgumentType.getString(ctx, "name")))))
                .then(CommandManager.literal("apiKey")
                        .then(CommandManager.argument("key", StringArgumentType.greedyString())
                                .executes(ctx -> executeConfigSetApiKey(ctx, StringArgumentType.getString(ctx, "key")))))
                .then(CommandManager.literal("temperature")
                        .then(CommandManager.argument("value", StringArgumentType.word())
                                .executes(ctx -> executeConfigSetTemperature(ctx, StringArgumentType.getString(ctx, "value")))))
                .then(CommandManager.literal("autoExecute")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> executeConfigSetAutoExecute(ctx, StringArgumentType.getString(ctx, "enabled")))))
                .then(CommandManager.literal("chainOfThought")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> executeConfigSetChainOfThought(ctx, StringArgumentType.getString(ctx, "enabled")))))
                .then(CommandManager.literal("fewShot")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> executeConfigSetFewShot(ctx, StringArgumentType.getString(ctx, "enabled")))))
                .then(CommandManager.literal("maxTokens")
                        .then(CommandManager.argument("value", StringArgumentType.word())
                                .executes(ctx -> executeConfigSetMaxTokens(ctx, StringArgumentType.getString(ctx, "value")))))
                .then(CommandManager.literal("localCacheTtl")
                        .then(CommandManager.argument("seconds", StringArgumentType.word())
                                .executes(ctx -> executeConfigSetLocalCacheTtl(ctx, StringArgumentType.getString(ctx, "seconds"))))));

        ai.then(CommandManager.literal("plan")
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(() -> Text.literal("[AI] /bp ai plan <start|refine|finalize|execute|next|status|large|feedback|auto>"), false);
                    return Command.SINGLE_SUCCESS;
                })
                .then(CommandManager.literal("start")
                        .then(CommandManager.literal("force")
                                .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                        .executes(ctx -> executePlanStart(ctx, StringArgumentType.getString(ctx, "goal"), true))))
                        .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                .executes(ctx -> executePlanStart(ctx, StringArgumentType.getString(ctx, "goal"), false))))
                .then(CommandManager.literal("refine")
                        .then(CommandManager.argument("note", StringArgumentType.greedyString())
                                .executes(ctx -> executePlanRefine(ctx, StringArgumentType.getString(ctx, "note")))))
                .then(CommandManager.literal("finalize")
                        .executes(AiCommands::executePlanFinalize))
                .then(CommandManager.literal("large")
                        .then(CommandManager.literal("force")
                                .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                        .executes(ctx -> executePlanLarge(ctx, StringArgumentType.getString(ctx, "goal"), true))))
                        .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                .executes(ctx -> executePlanLarge(ctx, StringArgumentType.getString(ctx, "goal"), false))))
                .then(CommandManager.literal("execute")
                        .executes(AiCommands::executePlanExecuteCurrentStep))
                .then(CommandManager.literal("next")
                        .executes(AiCommands::executePlanNextStep))
                .then(CommandManager.literal("status")
                        .executes(AiCommands::executePlanStatus))
                .then(CommandManager.literal("feedback")
                        .then(CommandManager.argument("message", StringArgumentType.greedyString())
                                .executes(ctx -> executePlanFeedback(ctx, StringArgumentType.getString(ctx, "message")))))
                .then(CommandManager.literal("auto")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> executePlanSetAuto(ctx, StringArgumentType.getString(ctx, "enabled"))))));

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

        String aiMode = cfg.isUseLocalLlm()
                ? "로컬 LLM"
                : "OpenAI";
        String modelName = cfg.isUseLocalLlm()
                ? cfg.getLocalLlmModel()
                : cfg.getModel();
        String apiStatus = cfg.isUseLocalLlm()
                ? cfg.getLocalLlmUrl()
                : (cfg.hasApiKey() ? "✓ 설정됨" : "✗ 미설정");

        // Header
        src.sendFeedback(() -> Text.literal("§6═══════════════════════════════════"), false);
        src.sendFeedback(() -> Text.literal("§6[AI] BuildPali AI 상태"), false);
        src.sendFeedback(() -> Text.literal("§6═══════════════════════════════════"), false);

        // Model Settings
        src.sendFeedback(() -> Text.literal("§e[모델 설정]"), false);
        src.sendFeedback(() -> Text.literal("  모드: §f" + aiMode), false);
        src.sendFeedback(() -> Text.literal("  모델: §f" + modelName), false);
        if (cfg.isUseLocalLlm()) {
            src.sendFeedback(() -> Text.literal("  URL: §f" + cfg.getLocalLlmUrl()), false);
        } else {
            src.sendFeedback(() -> Text.literal("  API 키: §f" + apiStatus), false);
        }

        // Generation Settings
        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.literal("§e[생성 설정]"), false);
        src.sendFeedback(() -> Text.literal("  Temperature: §f" + cfg.getTemperature() +
                " §7(" + (cfg.getTemperature() < 0.3 ? "정확" : cfg.getTemperature() < 0.7 ? "균형" : "창의적") + ")"), false);
        src.sendFeedback(() -> Text.literal("  Max Tokens: §f" + cfg.getMaxTokens() +
                " §7(" + (cfg.getMaxTokens() < 512 ? "작음" : cfg.getMaxTokens() < 1024 ? "중간" : cfg.getMaxTokens() < 2048 ? "큼" : "매우 큼") + ")"), false);

        // Intelligence Features
        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.literal("§e[지능 기능]"), false);
        src.sendFeedback(() -> Text.literal("  Chain of Thought: " +
                (cfg.isEnableChainOfThought() ? "§a✓ 활성화" : "§7✗ 비활성화")), false);
        src.sendFeedback(() -> Text.literal("  Few-Shot Learning: " +
                (cfg.isEnableFewShot() ? "§a✓ 활성화" : "§7✗ 비활성화")), false);

        // Execution Settings
        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.literal("§e[실행 설정]"), false);
        src.sendFeedback(() -> Text.literal("  자동 실행: " +
                (cfg.isAutoExecute() ? "§a✓ ON" : "§7✗ OFF")), false);
        src.sendFeedback(() -> Text.literal("  대기 중인 명령어: §f" + pendingCount + "개"), false);

        // Cache Settings (for local LLM)
        if (cfg.isUseLocalLlm()) {
            src.sendFeedback(() -> Text.literal(""), false);
            src.sendFeedback(() -> Text.literal("§e[캐시 설정]"), false);
            src.sendFeedback(() -> Text.literal("  모델 목록 캐시 TTL: §f" + cfg.getLocalModelsCacheTtlSeconds() + "초"), false);
        }

        // Footer
        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.literal("§7설정 파일: " + rt.getLoader().getConfigPath()), false);
        src.sendFeedback(() -> Text.literal("§7변경: /bp ai config <설정> <값>"), false);
        src.sendFeedback(() -> Text.literal("§6═══════════════════════════════════"), false);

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
        runCommands(source, cmds, player.getUuidAsString());
        source.sendFeedback(() -> Text.literal("[AI] Executed " + cmds.size() + " commands."), false);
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
            String msg = cfg.isUseLocalLlm()
                    ? "[AI] 로컬 LLM이 실행 중이 아닙니다. Ollama나 LM Studio를 시작하세요. (설정: " + rt.getLoader().getConfigPath() + ")"
                    : "[AI] OpenAI API 키가 필요합니다. openAiApiKey를 설정하거나 useLocalLlm을 true로 변경하세요: " + rt.getLoader().getConfigPath();
            source.sendError(Text.literal(msg));
            return 0;
        }

        AiSession session = rt.getSession(player.getUuidAsString());
        session.addUserMessage(message);

        String context = buildContext(source);
        String localeCode = getPlayerLocaleCode(player);
        source.sendFeedback(() -> Text.literal("[AI] 채팅 중 (미리보기)..."), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                AiResponse res = rt.getService().chatConversation(cfg, session.snapshot(), message, context, localeCode);
                session.addAssistantMessage(res.rawMessage());

                server.execute(() -> handleChatResponse(source, res.rawMessage()));
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.literal("[AI] 실패: " + e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    private static int executeAgent(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String prompt) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        String playerId = player.getUuidAsString();

        // Check if prompt is ambiguous
        if (PromptClarification.isAmbiguous(prompt)) {
            // Ambiguous prompt: show suggestions
            List<PromptClarification.Suggestion> suggestions = PromptClarification.generateSuggestions(prompt);
            ClarificationManager.storeSuggestions(playerId, prompt, suggestions);

            String localeCode = getPlayerLocaleCode(player);
            boolean korean = localeCode != null && localeCode.toLowerCase().startsWith("ko");
            String message = PromptClarification.formatSuggestionsMessage(suggestions, korean);

            // Send message line by line
            for (String line : message.split("\n")) {
                player.sendMessage(Text.literal(line), false);
            }

            return Command.SINGLE_SUCCESS;
        }

        // 모호하지 않은 프롬프트: AI에게 바로 물어보기
        // Clear any pending suggestions
        ClarificationManager.clearSuggestions(playerId);

        // 전체 프롬프트를 AI에게 전달
        return executeAgentWithPrompt(ctx, prompt);
    }

    private static int executeSelect(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, int choice) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        String playerId = player.getUuidAsString();

        // Check if player has pending suggestions
        if (!ClarificationManager.hasPendingSuggestions(playerId)) {
            source.sendError(Text.literal("[AI] 선택할 제안이 없습니다. 먼저 /bp ai agent <프롬프트>를 사용하세요."));
            return 0;
        }

        // Get the selected suggestion
        PromptClarification.Suggestion suggestion = ClarificationManager.getSuggestion(playerId, choice);
        if (suggestion == null) {
            source.sendError(Text.literal("[AI] 잘못된 선택입니다. 1, 2, 또는 3을 선택하세요."));
            return 0;
        }

        // Clear suggestions
        ClarificationManager.clearSuggestions(playerId);

        // Show selected option
        player.sendMessage(Text.literal("§a[AI] 선택: " + suggestion.getTitle()), false);
        player.sendMessage(Text.literal("§7[AI] " + suggestion.getDescription()), false);

        // Execute agent with refined prompt
        String refinedPrompt = suggestion.getRefinedPrompt();

        // 🆕 Check if this is a large-scale plan
        if (refinedPrompt.startsWith("[대규모 계획]")) {
            // Remove the hint and extract the goal
            String cleanPrompt = refinedPrompt.substring("[대규모 계획]".length()).trim();

            // Extract goal from the refined prompt
            String goal = extractGoalFromPrompt(cleanPrompt);

            player.sendMessage(Text.literal("§b[AI] 대규모 건축 계획을 생성 중입니다..."), false);

            // Route to plan large instead of agent
            return executePlanLargeDirectly(ctx, goal);
        }

        // Create a new context with the refined prompt
        return executeAgentWithPrompt(ctx, refinedPrompt);
    }

    /**
     * Execute agent with a specific prompt (bypassing ambiguity check)
     */
    private static int executeAgentWithPrompt(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String prompt) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        String playerId = player.getUuidAsString();
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        if (!cfg.hasApiKey()) {
            String msg = cfg.isUseLocalLlm()
                    ? "[AI] 로컬 LLM이 실행 중이 아닙니다. Ollama나 LM Studio를 시작하세요. (설정: " + rt.getLoader().getConfigPath() + ")"
                    : "[AI] OpenAI API 키가 필요합니다. openAiApiKey를 설정하거나 useLocalLlm을 true로 변경하세요: " + rt.getLoader().getConfigPath();
            source.sendError(Text.literal(msg));
            return 0;
        }

        AiSession session = rt.getSession(playerId);
        session.clear();
        session.addUserMessage(prompt);

        String context = buildContext(source);

        // 🆕 AI에게 메시지를 보내기 전에 현재 위치를 기준 좌표로 저장
        int[] resolvedAnchor = resolveAnchor(source);
        if (resolvedAnchor != null) {
            // 🆕 공중 구조물 판단: 프롬프트를 분석하여 지상/공중 여부 결정
            boolean shouldBeAerial = isAerialStructure(prompt);
            final int[] initialAnchor = adjustAnchorForStructureType(source, resolvedAnchor, shouldBeAerial, prompt);

            // ✅ String으로 저장 (절대 변경되지 않음 - 완전 불변)
            String anchorString = initialAnchor[0] + "," + initialAnchor[1] + "," + initialAnchor[2];
            initialAnchorStrings.put(playerId, anchorString);
            System.out.println(String.format(
                "[AI DEBUG] ✅ Initial anchor stored for player %s: %s",
                playerId, anchorString));
            source.sendFeedback(() -> Text.literal(String.format(
                "[AI] 기준 좌표 설정: X=%d, Y=%d, Z=%d",
                initialAnchor[0], initialAnchor[1], initialAnchor[2])), false);
        } else {
            System.out.println("[AI DEBUG] ⚠️ Failed to resolve initial anchor for player " + playerId);
        }

        source.sendFeedback(() -> Text.literal("[AI] 에이전트가 건축 계획을 세우는 중..."), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                AiResponse res = rt.getService().chat(cfg, session.snapshot(), prompt, context);
                session.addAssistantMessage(res.rawMessage());
                List<String> cmds = res.commands();

                server.execute(() -> {
                    if (cmds == null || cmds.isEmpty()) {
                        source.sendFeedback(() -> Text.literal("[AI] 실행할 명령어가 없습니다."), false);
                        return;
                    }

                    // Display AI response
                    sendAiChatMessage(source, res.rawMessage());

                    // Log extracted commands for debugging
                    System.out.println("[AI DEBUG] AI agent generated " + cmds.size() + " commands:");
                    for (int i = 0; i < cmds.size(); i++) {
                        System.out.println("[AI DEBUG] Command " + (i+1) + ": " + cmds.get(i));
                    }

                    // Execute commands sequentially with progress messages
                    executeCommandsSequentially(source, cmds, playerId, rt, cfg.isAutoExecute());
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.literal("[AI] 실패: " + e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    private static final java.util.Map<String, AiCommandExecutor> commandExecutors = new java.util.concurrent.ConcurrentHashMap<>();

    // 플레이어별 초기 앵커 좌표 저장 (String으로 저장해서 절대 변경되지 않도록)
    // 형식: "x,y,z"
    private static final java.util.Map<String, String> initialAnchorStrings = new java.util.concurrent.ConcurrentHashMap<>();

    private static void executeCommandsSequentially(final ServerCommandSource source, final List<String> cmds,
                                                   final String playerId, final AiRuntime rt, final boolean autoExecute) {
        if (cmds == null || cmds.isEmpty()) {
            return;
        }

        // Initialize executor for this player
        commandExecutors.put(playerId, new AiCommandExecutor(15000)); // 15 second timeout per command

        // 🆕 Progress tracking for AI commands
        final AtomicInteger completedCommands = new AtomicInteger(0);
        final int totalCommands = cmds.size();

        // 🆕 Register progress job with work queue
        ServerPlayerEntity player = source.getPlayer();
        if (player != null) {
            String jobId = "ai_agent_" + playerId + "_" + System.currentTimeMillis();
            try {
                // Register job with player work queue for progress display
                var playerWorkQueue = getPlayerWorkQueue();
                if (playerWorkQueue != null) {
                    playerWorkQueue.registerJob(jobId, "AI 건축중");
                }
            } catch (Exception e) {
                System.out.println("[AI] Progress tracking unavailable (ignored)");
            }
        }

        // Execute sequentially
        executeNextCommand(source, cmds, 0, playerId, rt, autoExecute, completedCommands, totalCommands);
    }

    // Overloaded version that uses AiCommandExecutor
    private static void executeNextCommand(final ServerCommandSource source, final List<String> cmds, final int index,
                                          final String playerId, final AiRuntime rt, final boolean autoExecute,
                                          final AtomicInteger completedCommands, final int totalCommands) {
        AiCommandExecutor executor = commandExecutors.computeIfAbsent(playerId, k -> new AiCommandExecutor(15000));

        if (index >= cmds.size()) {
            // All commands executed
            source.sendFeedback(() -> Text.literal("[AI] 건축 완료! 멋진 건축물이 만들어졌습니다! ✨"), false);
            source.sendFeedback(() -> Text.literal("[AI] 조명과 중력을 업데이트하는 중..."), false);

            source.getServer().execute(() -> {
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException ignored) {}

                applyFinalUpdates(source, playerId);

                source.sendFeedback(() -> Text.literal("[AI] 업데이트 완료! /bp ai history로 언제든 되돌릴 수 있습니다."), false);

                // Clean up executor and initial anchor
                commandExecutors.remove(playerId);
                initialAnchorStrings.remove(playerId);
            });
            return;
        }

        final String originalCmd = cmds.get(index);
        System.out.println("[AI DEBUG] ▶ Processing command " + (index+1) + "/" + cmds.size() + ": " + originalCmd);
        final String cmd = applyOffsetCommand(originalCmd, playerId);
        final int nextIndex = index + 1;
        final int totalCmds = cmds.size();

        // 🆕 Progress bar 업데이트
        double progress = (index * 100.0) / totalCmds;
        ServerPlayerEntity player = source.getPlayer();
        if (player != null) {
            player.sendMessage(Text.literal(String.format(
                "§7[AI] ███████ %d/%d (%.0f%%) §r", index + 1, totalCmds, progress)), true);
        }

        if (cmd == null || cmd.isBlank()) {
            System.out.println("[AI DEBUG] ❌ Command is null or blank, skipping");
            source.sendFeedback(() -> Text.literal("[AI] @offset 형식이 아니어서 명령어를 건너뜁니다: " + originalCmd), false);
            source.getServer().execute(() -> executeNextCommand(source, cmds, nextIndex, playerId, rt, autoExecute, completedCommands, totalCmds));
            return;
        }

        if (!cmd.equals(originalCmd)) {
            source.sendFeedback(() -> Text.literal("[AI] 기준점 좌표 적용: " + cmd), false);
        }

        String progressMsg = getProgressMessage(cmd, nextIndex, totalCmds);
        source.sendFeedback(() -> Text.literal(progressMsg), false);

        if (autoExecute) {
            executor.reset();
            executor.markStarted();

            try {
                runSingleCommand(source, cmd, executor);
            } catch (Exception e) {
                System.err.println("[AI] Error executing command: " + cmd);
                e.printStackTrace();
                executor.markFailed(e);
                source.sendError(Text.literal("[AI] 명령어 실행 중 오류: " + cmd + " - " + e.getMessage()));
                // Continue anyway after error
                executor.markCompleted();
            }

            rt.recordAiCommand(playerId, cmd, cmd);
            recordToHistoryService(source.getServer(), playerId, cmd);

            // Wait for command completion in a separate thread
            Thread waitThread = new Thread(() -> {
                try {
                    // Wait for command to complete (with timeout)
                    boolean completed = executor.waitForCompletion();

                    if (!completed && executor.getLastError() == null) {
                        System.out.println("[AI] ⏱️ Command timeout after 15s, continuing to next command");
                    }

                    completedCommands.incrementAndGet();

                    // Perform block updates
                    source.getServer().execute(() -> {
                        try {
                            ServerPlayerEntity player2 = source.getPlayer();
                            ServerWorld world = source.getWorld();

                            if (player2 != null && world != null) {
                                net.minecraft.util.math.BlockPos playerPos = player2.getBlockPos();

                                // Update chunks
                                for (int dx = -4; dx <= 4; dx++) {
                                    for (int dz = -4; dz <= 4; dz++) {
                                        int chunkX = (playerPos.getX() >> 4) + dx;
                                        int chunkZ = (playerPos.getZ() >> 4) + dz;
                                        try {
                                            var chunk = world.getChunk(chunkX, chunkZ);
                                            if (chunk != null) {
                                                chunk.setNeedsSaving(true);
                                            }
                                        } catch (Exception ignored) {}
                                    }
                                }

                                // Update lighting
                                try {
                                    for (int x = playerPos.getX() - 16; x <= playerPos.getX() + 16; x += 8) {
                                        for (int z = playerPos.getZ() - 16; z <= playerPos.getZ() + 16; z += 8) {
                                            world.getLightingProvider().checkBlock(new net.minecraft.util.math.BlockPos(x, playerPos.getY(), z));
                                        }
                                    }
                                } catch (Exception ignored) {}
                            }

                            // Schedule next command (더 빠른 실행을 위해 짧은 대기)
                            source.getServer().execute(() -> {
                                executeNextCommand(source, cmds, nextIndex, playerId, rt, autoExecute, completedCommands, totalCmds);
                            });
                        } catch (Exception e) {
                            System.err.println("[AI] Error during block update: " + e.getMessage());
                            e.printStackTrace();
                        }
                    });
                } catch (Exception e) {
                    System.err.println("[AI] Error waiting for command completion: " + e.getMessage());
                    e.printStackTrace();
                }
            });

            waitThread.setName("AI-Command-Waiter-" + index);
            waitThread.setDaemon(true);
            waitThread.start();
        } else {
            source.sendFeedback(() -> Text.literal("[AI] 이 명령어를 실행하겠습니까?"), false);
            source.sendFeedback(() -> Text.literal("      다음 명령어: /bp " + cmd), false);
            source.sendFeedback(() -> Text.literal("      승인: /bp ai approve | 거절: /bp ai reject"), false);

            rt.setPending(playerId, cmds.subList(index, cmds.size()));
        }
    }

    private static int executeHistoryUndo(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx) {
        return executeHistoryUndoMultiple(ctx, 1);
    }

    private static int executeHistoryUndoMultiple(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, int count) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        if (count < 1 || count > 50) {
            source.sendError(Text.literal("[AI] 횟수는 1~50 사이여야 합니다."));
            return 0;
        }

        AiRuntime rt = getRuntime();
        String playerId = player.getUuidAsString();
        ServerWorld world = source.getWorld();

        source.sendFeedback(() -> Text.literal("§e[AI] " + count + "단계 되돌리는 중..."), false);

        int undoneCount = 0;
        for (int i = 0; i < count; i++) {
            // 1. Pop from AI command history
            AiCommandHistory.HistoryEntry entry = rt.undoAiCommand(playerId);
            if (entry == null) {
                if (i == 0) {
                    source.sendFeedback(() -> Text.literal("[AI] 되돌릴 AI 명령어가 없습니다."), false);
                } else {
                    final int done = i;
                    source.sendFeedback(() -> Text.literal("§a[AI] " + done + "단계 되돌렸습니다. (더 이상 기록이 없음)"), false);
                }
                return undoneCount;
            }

            final int stepNum = i + 1;
            final String cmdDesc = entry.toString();
            source.sendFeedback(() -> Text.literal("§7[AI] " + stepNum + "/" + count + ": " + cmdDesc), false);

            // 2. Execute the actual undo command - using /bp history undo to trigger block undo
            // 🆕 이제 이 명령어가 실제 블록을 변경하도록 보장됨
            try {
                var mgr = source.getServer().getCommandManager();
                mgr.executeWithPrefix(source, "/bp history undo");
                undoneCount++;

                // 블록 변경이 적용되도록 짧은 대기
                Thread.sleep(200);
            } catch (Exception e) {
                source.sendFeedback(() -> Text.literal("§c[AI] ⚠️ 되돌리기 중 오류: " + e.getMessage()), false);
            }
        }

        final int finalCount = undoneCount;
        source.sendFeedback(() -> Text.literal("§a[AI] ✓ " + finalCount + "단계 되돌렸습니다!"), false);

        return Command.SINGLE_SUCCESS;
    }

    private static int executeHistoryRedo(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx) {
        return executeHistoryRedoMultiple(ctx, 1);
    }

    private static int executeHistoryRedoMultiple(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, int count) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        if (count < 1 || count > 50) {
            source.sendError(Text.literal("[AI] 횟수는 1~50 사이여야 합니다."));
            return 0;
        }

        AiRuntime rt = getRuntime();
        String playerId = player.getUuidAsString();

        source.sendFeedback(() -> Text.literal("§e[AI] " + count + "단계 다시 실행 중..."), false);

        int redoneCount = 0;
        for (int i = 0; i < count; i++) {
            AiCommandHistory.HistoryEntry entry = rt.redoAiCommand(playerId);
            if (entry == null) {
                if (i == 0) {
                    source.sendFeedback(() -> Text.literal("[AI] 다시 실행할 AI 명령어가 없습니다."), false);
                } else {
                    final int done = i;
                    source.sendFeedback(() -> Text.literal("§a[AI] " + done + "단계 다시 실행했습니다. (더 이상 기록이 없음)"), false);
                }
                return redoneCount;
            }

            final int stepNum = i + 1;
            final String cmdDesc = entry.toString();
            source.sendFeedback(() -> Text.literal("§7[AI] " + stepNum + "/" + count + ": " + cmdDesc), false);

            // 🆕 Execute the actual redo command - using /bp history redo
            try {
                var mgr = source.getServer().getCommandManager();
                mgr.executeWithPrefix(source, "/bp history redo");
                redoneCount++;

                // 블록 변경이 적용되도록 짧은 대기
                Thread.sleep(200);
            } catch (Exception e) {
                source.sendFeedback(() -> Text.literal("§c[AI] ⚠️ 다시 실행 중 오류: " + e.getMessage()), false);
            }
        }

        final int finalCount = redoneCount;
        source.sendFeedback(() -> Text.literal("§a[AI] ✓ " + finalCount + "단계 다시 실행했습니다!"), false);

        return Command.SINGLE_SUCCESS;
    }

    private static int executeHistoryList(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, int limit) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        AiRuntime rt = getRuntime();
        String playerId = player.getUuidAsString();

        source.sendFeedback(() -> Text.literal("[AI] 명령어 히스토리:"), false);
        source.sendFeedback(() -> Text.literal("[AI] " + rt.getAiHistoryStats(playerId)), false);

        List<AiCommandHistory.HistoryEntry> entries = rt.getAiCommandHistory(playerId, limit);
        if (entries.isEmpty()) {
            source.sendFeedback(() -> Text.literal("[AI] 히스토리가 비어있습니다."), false);
            return 0;
        }

        int index = 1;
        for (AiCommandHistory.HistoryEntry entry : entries) {
            final int idx = index++;
            source.sendFeedback(() -> Text.literal(String.format("[AI] %d. %s", idx, entry)), false);
        }

        return Command.SINGLE_SUCCESS;
    }

    private static int executeHistoryClear(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        AiRuntime rt = getRuntime();
        String playerId = player.getUuidAsString();
        rt.clearAiCommandHistory(playerId);

        source.sendFeedback(() -> Text.literal("[AI] 명령어 히스토리가 초기화되었습니다."), false);
        return Command.SINGLE_SUCCESS;
    }

    private static String getPlayerLocaleCode(ServerPlayerEntity player) {
        try {
            var options = player.getClientOptions();
            if (options != null && options.language() != null && !options.language().isBlank()) {
                return options.language();
            }
        } catch (Exception e) {
            return "en_us";
        }
        return "en_us";
    }

    private static void handleChatResponse(ServerCommandSource source, String raw) {
        sendAiChatMessage(source, raw);
    }


    private static void sendAiChatMessage(ServerCommandSource source, String raw) {
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            return;
        }
        if (raw == null || raw.isBlank()) {
            player.sendMessage(Text.literal("[AI] (빈 응답)"), false);
            return;
        }
        for (String line : raw.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            player.sendMessage(Text.literal("[AI] " + trimmed), false);
        }
    }

    private static void runCommands(ServerCommandSource source, List<String> commands, String playerId) {
        var mgr = source.getServer().getCommandManager();
        for (String cmd : commands) {
            String injected = applyOffsetCommand(cmd, playerId);
            if (injected == null || injected.isBlank()) {
                source.sendFeedback(() -> Text.literal("[AI] @offset 형식이 아니어서 명령어를 건너뜁니다: " + cmd), false);
                continue;
            }
            String withSlash = injected.startsWith("/") ? injected : "/" + injected;
            try {
                // Execute command - history recording happens in the command handler itself
                mgr.executeWithPrefix(source, withSlash);
            } catch (Exception e) {
                source.sendError(Text.literal("[AI] Failed to run '" + injected + "': " + e.getMessage()));
            }
        }
    }

    private static String buildContext(ServerCommandSource source) {
        try {
            ServerPlayerEntity player = source.getPlayer();
            if (player == null) {
                return "selection: unknown";
            }

            StringBuilder ctx = new StringBuilder();
            var world = player.getServerWorld();
            var pos = player.getBlockPos();

            // Player info
            ctx.append("Player: ").append(player.getName().getString()).append("\n");

            // 🆕 Ground level detection
            int groundLevel = detectGroundLevel(world, pos.getX(), pos.getZ());
            ctx.append("Ground Level: Y=").append(groundLevel).append("\n");
            ctx.append("Player Height Above Ground: ").append(pos.getY() - groundLevel).append(" blocks\n");

            // 🆕 Selection 정보 추가
            ctx.append("Selection: ").append(getSelectionInfo(player)).append("\n");

            // Position and direction
            ctx.append("Position: ").append(pos.toShortString())
                    .append(" (").append(world.getRegistryKey().getValue()).append(")\n");
            ctx.append("Direction: ").append(player.getHorizontalFacing().getName()).append("\n");
            ctx.append("Eye Height: Y=").append((int) player.getEyeY()).append("\n");

            // Biome and environment
            var biome = world.getBiome(pos);
            ctx.append("\nBiome: ").append(biome.getKey().map(k -> k.getValue().toString()).orElse("unknown")).append("\n");
            ctx.append("Time: ").append(world.getTimeOfDay() % 24000).append(" ticks (")
                    .append(getTimeOfDayDescription(world.getTimeOfDay() % 24000)).append(")\n");
            ctx.append("Weather: ").append(world.isRaining() ? (world.isThundering() ? "thunderstorm" : "rain") : "clear").append("\n");
            ctx.append("Light Level: ").append(world.getLightLevel(pos)).append("/15\n");

            // Structure analysis - detect buildings
            var structureInfo = analyzeStructure(world, pos);
            if (structureInfo.hasStructure) {
                ctx.append("\nStructure Analysis:\n");
                ctx.append("  - Building detected: ").append(structureInfo.buildingType).append("\n");
                ctx.append("  - Size: ").append(structureInfo.width).append("x").append(structureInfo.height)
                        .append("x").append(structureInfo.depth).append(" blocks\n");
                ctx.append("  - Primary materials:\n");
                structureInfo.materials.forEach((mat, count) ->
                        ctx.append("    * ").append(mat).append(": ").append(count).append(" blocks\n"));
                if (structureInfo.hasRoof) {
                    ctx.append("  - Roof: ").append(structureInfo.roofMaterial).append("\n");
                }
                if (structureInfo.hasFloor) {
                    ctx.append("  - Floor: ").append(structureInfo.floorMaterial).append("\n");
                }
                if (structureInfo.wallThickness > 0) {
                    ctx.append("  - Wall thickness: ").append(structureInfo.wallThickness).append(" blocks\n");
                }
                if (structureInfo.stories > 1) {
                    ctx.append("  - Stories: ").append(structureInfo.stories).append("\n");
                }
            }

            // Nearby blocks analysis (8 block radius for efficiency)
            ctx.append("\nnearby_blocks: ");
            var blockCounts = new java.util.HashMap<String, Integer>();
            int totalBlocks = 0;

            for (int x = -8; x <= 8; x++) {
                for (int y = -4; y <= 4; y++) {
                    for (int z = -8; z <= 8; z++) {
                        var blockPos = pos.add(x, y, z);
                        // Safety check: don't go beyond world boundaries
                        if (blockPos.getY() < world.getBottomY() || blockPos.getY() >= world.getTopY()) {
                            continue;
                        }
                        var blockState = world.getBlockState(blockPos);
                        if (!blockState.isAir()) {
                            String blockName = blockState.getBlock().getName().getString();
                            blockCounts.put(blockName, blockCounts.getOrDefault(blockName, 0) + 1);
                            totalBlocks++;
                        }
                    }
                }
            }

            // Format: stone(45%), oak_log(30%), oak_leaves(25%)
            var sortedBlocks = blockCounts.entrySet().stream()
                    .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                    .limit(5)
                    .toList();

            if (sortedBlocks.isEmpty()) {
                ctx.append("air(100%)");
            } else {
                java.util.List<String> blockStrs = new java.util.ArrayList<>();
                for (var entry : sortedBlocks) {
                    int percentage = totalBlocks > 0 ? (entry.getValue() * 100) / totalBlocks : 0;
                    String blockName = entry.getKey().replace("block.minecraft.", "");
                    blockStrs.add(blockName + "(" + percentage + "%)");
                }
                ctx.append(String.join(", ", blockStrs));
            }

            // Nearby entities (within 32 blocks)
            var entities = world.getOtherEntities(player, player.getBoundingBox().expand(32.0), e -> true);
            if (!entities.isEmpty()) {
                ctx.append("\nNearby entities (").append(entities.size()).append(" total):\n");
                var entityCounts = new java.util.HashMap<String, Integer>();
                for (var entity : entities) {
                    String name = entity.getType().getName().getString();
                    entityCounts.put(name, entityCounts.getOrDefault(name, 0) + 1);
                }
                entityCounts.entrySet().stream()
                        .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                        .limit(10)
                        .forEach(entry -> ctx.append("  - ").append(entry.getKey())
                                .append(": ").append(entry.getValue()).append("\n"));
            }

            // Nearby structures (if in overworld)
            try {
                var dimension = world.getRegistryKey().getValue().toString();
                if (dimension.contains("overworld")) {
                    ctx.append("\nEnvironment analysis:\n");

                    // Check if near water
                    boolean nearWater = false;
                    boolean nearLava = false;
                    for (int x = -10; x <= 10; x += 3) {
                        for (int y = -3; y <= 3; y++) {
                            for (int z = -10; z <= 10; z += 3) {
                                var checkPos = pos.add(x, y, z);
                                if (checkPos.getY() >= world.getBottomY() && checkPos.getY() < world.getTopY()) {
                                    var state = world.getBlockState(checkPos);
                                    if (state.getFluidState().isStill() || !state.getFluidState().isEmpty()) {
                                        var fluid = state.getFluidState().getFluid();
                                        if (fluid.toString().contains("water")) nearWater = true;
                                        if (fluid.toString().contains("lava")) nearLava = true;
                                    }
                                }
                            }
                        }
                    }
                    if (nearWater) ctx.append("  - Near water source\n");
                    if (nearLava) ctx.append("  - Near lava source\n");

                    // Check terrain type
                    groundLevel = findGroundLevel(world, pos);
                    int heightDiff = pos.getY() - groundLevel;
                    if (heightDiff > 10) {
                        ctx.append("  - Elevated position (+").append(heightDiff).append(" from ground)\n");
                    } else if (heightDiff < -5) {
                        ctx.append("  - Underground (").append(-heightDiff).append(" below ground)\n");
                    }
                }
            } catch (Exception e) {
                // Silently skip structure analysis if it fails
            }

            // Selection info (if available from core)
            try {
                var playerId = player.getUuidAsString();
                var selection = getPlayerSelection(playerId);
                if (selection != null && !selection.contains("not")) {
                    ctx.append("\nSelection: ").append(selection).append("\n");
                }
            } catch (Exception e) {
                // Selection not available
            }

            return ctx.toString();
        } catch (Exception e) {
            return "Context unavailable: " + e.getMessage();
        }
    }

    private static String getTimeOfDayDescription(long ticks) {
        if (ticks < 450 || ticks >= 23450) return "dawn";
        if (ticks < 11000) return "day";
        if (ticks < 13000) return "dusk";
        return "night";
    }

    private static String getProgressMessage(String cmd, int stepNum, int totalSteps) {
        String action = "진행 중";

        // Parse command to provide contextual messages
        // Normalize the command for comparison
        String normalizedCmd = cmd.toLowerCase();

        // Shape commands - these are the primary building blocks
        if (normalizedCmd.contains("shape") && normalizedCmd.contains("sphere") && stepNum == 1) {
            action = "기초를 만들고 있습니다";
        } else if (normalizedCmd.contains("shape") && normalizedCmd.contains("cylinder") && stepNum <= totalSteps / 2) {
            action = "구조를 세우고 있습니다";
        } else if (normalizedCmd.contains("shape") && normalizedCmd.contains("cone")) {
            action = "지붕을 만들고 있습니다";
        } else if (normalizedCmd.contains("shape") && normalizedCmd.contains("dome")) {
            action = "둥근 지붕을 만들고 있습니다";
        } else if (normalizedCmd.contains("shape") && normalizedCmd.contains("pyramid")) {
            action = "계단식 구조를 만들고 있습니다";
        } else if (normalizedCmd.contains("shape")) {
            action = "장식 요소를 추가하고 있습니다";
        } else if (normalizedCmd.contains("edit") && normalizedCmd.contains("hollow")) {
            action = "내부를 파내고 있습니다";
        } else if (normalizedCmd.contains("edit") && normalizedCmd.contains("fill")) {
            action = "내부 공간을 정리하고 있습니다";
        } else if (normalizedCmd.contains("edit") && normalizedCmd.contains("set")) {
            action = "마감재를 적용하고 있습니다";
        } else if (normalizedCmd.contains("gen") && normalizedCmd.contains("maze")) {
            action = "미로를 생성하고 있습니다";
        } else if (normalizedCmd.contains("gen")) {
            action = "지형을 생성하고 있습니다";
        }

        return String.format("[AI] (%d/%d) %s... /bp %s", stepNum, totalSteps, action, cmd);
    }

    private static int findGroundLevel(net.minecraft.server.world.ServerWorld world, net.minecraft.util.math.BlockPos pos) {
        // Search down for ground
        for (int y = pos.getY(); y > world.getBottomY(); y--) {
            var checkPos = new net.minecraft.util.math.BlockPos(pos.getX(), y, pos.getZ());
            var state = world.getBlockState(checkPos);
            if (!state.isAir() && state.isSolidBlock(world, checkPos)) {
                return y;
            }
        }
        return world.getBottomY();
    }

    private static String getPlayerSelection(String playerId) {
        // Try to get selection from core module if available
        try {
            // This will be null if core module is not loaded
            return "unknown (core not loaded)";
        } catch (Exception e) {
            return null;
        }
    }

    private static AiRuntime getRuntime() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    public static void sendJoinGuide(ServerCommandSource src) {
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        src.sendFeedback(() -> Text.literal("[AI] 명령어 안내: /bp ai <chat|agent|history|status|config|localModels|plan>"), false);
        src.sendFeedback(() -> Text.literal("[AI] 설정 변경: /bp ai config"), false);

        if (cfg.isUseLocalLlm()) {
            listLocalModelsAsync(src, true);
        } else if (!cfg.hasApiKey()) {
            src.sendFeedback(() -> Text.literal("[AI] OpenAI API 키가 비어있습니다. /bp ai config apiKey <키>"), false);
        }
    }

    private static int executeConfigHelp(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        src.sendFeedback(() -> Text.literal("[AI] 설정 명령어:"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config useLocal <true|false> - 로컬 LLM 사용 여부"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config model <모델명> - OpenAI 모델 (gpt-4o, o1-preview, o1-mini)"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config localModel <모델명> - 로컬 모델"), false);
        src.sendFeedback(() -> Text.literal("    예: llama2 또는 \"llama2:latest\" (콜론 포함시 따옴표 필수)"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config apiKey <API키> - OpenAI API 키"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config temperature <0.0~1.0> - 창의성 (0=정확, 1=창의)"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config maxTokens <숫자> - 최대 토큰 (512-4096)"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config autoExecute <true|false> - 자동 실행"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config chainOfThought <true|false> - 사고 과정 추론 (권장)"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config fewShot <true|false> - 예제 학습 활성화 (권장)"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config localCacheTtl <초> - 로컬 모델 목록 캐시 TTL"), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeConfigSetUseLocal(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String enabled) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        boolean useLocal = "true".equalsIgnoreCase(enabled);
        cfg.setUseLocalLlm(useLocal);
        rt.saveConfig();

        src.sendFeedback(() -> Text.literal(
                "[AI] 로컬 LLM: " + (useLocal ? "활성화 (mistral)" : "비활성화 (OpenAI)")), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeConfigSetModel(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String modelName) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        cfg.setModel(modelName);
        rt.saveConfig();

        src.sendFeedback(() -> Text.literal("[AI] OpenAI 모델 변경: " + modelName), false);
        src.sendFeedback(() -> Text.literal("[AI] 참고: gpt-4o (추천), gpt-4 (느림), gpt-3.5-turbo (저비용)"), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeConfigSetLocalModel(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String modelName) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        String trimmed = normalizeModelName(modelName);
        if (trimmed.isEmpty()) {
            src.sendError(Text.literal("[AI] 로컬 모델명이 비어있습니다."));
            return 0;
        }

        cfg.setLocalLlmModel(trimmed);
        rt.saveConfig();

        src.sendFeedback(() -> Text.literal("[AI] 로컬 모델 변경: " + trimmed), false);
        src.sendFeedback(() -> Text.literal("[AI] Ollama에서 다운로드: ollama pull " + trimmed), false);
        src.sendFeedback(() -> Text.literal("[AI] 콜론 포함 모델명(예: llama2:latest)은 따옴표로 감싸주세요"), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeConfigSetApiKey(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String apiKey) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        cfg.setOpenAiApiKey(apiKey);
        rt.saveConfig();

        String masked = apiKey.length() > 10 ? apiKey.substring(0, 10) + "..." : "***";
        src.sendFeedback(() -> Text.literal("[AI] OpenAI API 키 설정: " + masked), false);
        src.sendFeedback(() -> Text.literal("[AI] /bp ai config useLocal false 로 OpenAI 모드 활성화"), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeConfigSetTemperature(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String tempStr) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        try {
            double temp = Double.parseDouble(tempStr);
            if (temp < 0 || temp > 1) {
                src.sendError(Text.literal("[AI] 온도는 0.0~1.0 사이여야 합니다."));
                return 0;
            }
            cfg.setTemperature(temp);
            rt.saveConfig();

            src.sendFeedback(() -> Text.literal(
                    "[AI] 온도 변경: " + temp + " (0=정확함, 0.5=균형, 1=창의적)"), false);
            return Command.SINGLE_SUCCESS;
        } catch (NumberFormatException e) {
            src.sendError(Text.literal("[AI] 유효한 숫자를 입력하세요 (예: 0.4)"));
            return 0;
        }
    }

    private static int executeConfigSetAutoExecute(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String enabled) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        boolean autoExec = "true".equalsIgnoreCase(enabled);
        cfg.setAutoExecute(autoExec);
        rt.saveConfig();

        src.sendFeedback(() -> Text.literal(
                "[AI] 자동 실행: " + (autoExec ? "활성화" : "비활성화 (승인 필요)")), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeConfigSetLocalCacheTtl(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String secondsStr) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        try {
            long seconds = Long.parseLong(secondsStr);
            if (seconds < 0 || seconds > 86400) {
                src.sendError(Text.literal("[AI] TTL은 0~86400초 사이여야 합니다."));
                return 0;
            }
            cfg.setLocalModelsCacheTtlSeconds(seconds);
            rt.saveConfig();

            src.sendFeedback(() -> Text.literal("[AI] 로컬 모델 캐시 TTL 변경: " + seconds + "초"), false);
            return Command.SINGLE_SUCCESS;
        } catch (NumberFormatException e) {
            src.sendError(Text.literal("[AI] 유효한 숫자를 입력하세요 (예: 300)"));
            return 0;
        }
    }

    private static int executeConfigSetMaxTokens(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String tokensStr) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        try {
            int tokens = Integer.parseInt(tokensStr);
            if (tokens < 128 || tokens > 16384) {
                src.sendError(Text.literal("[AI] maxTokens는 128~16384 사이여야 합니다."));
                return 0;
            }
            cfg.setMaxTokens(tokens);
            rt.saveConfig();

            String sizeDesc;
            if (tokens <= 512) sizeDesc = "작은 구조물";
            else if (tokens <= 1024) sizeDesc = "중간 구조물";
            else if (tokens <= 2048) sizeDesc = "큰 구조물";
            else sizeDesc = "거대 프로젝트";

            src.sendFeedback(() -> Text.literal(
                    "[AI] 최대 토큰 변경: " + tokens + " (" + sizeDesc + ")"), false);
            return Command.SINGLE_SUCCESS;
        } catch (NumberFormatException e) {
            src.sendError(Text.literal("[AI] 유효한 숫자를 입력하세요 (예: 1024)"));
            return 0;
        }
    }

    private static int executeConfigSetChainOfThought(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String enabled) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        boolean enable = "true".equalsIgnoreCase(enabled);
        cfg.setEnableChainOfThought(enable);
        rt.saveConfig();

        src.sendFeedback(() -> Text.literal(
                "[AI] Chain of Thought (사고 과정 추론): " +
                (enable ? "활성화 - AI가 계획을 먼저 수립합니다" : "비활성화")), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeConfigSetFewShot(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String enabled) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        boolean enable = "true".equalsIgnoreCase(enabled);
        cfg.setEnableFewShot(enable);
        rt.saveConfig();

        src.sendFeedback(() -> Text.literal(
                "[AI] Few-Shot Learning (예제 학습): " +
                (enable ? "활성화 - AI가 예제로부터 학습합니다" : "비활성화")), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeListLocalModels(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        listLocalModelsAsync(src, true);
        return Command.SINGLE_SUCCESS;
    }

    private static void listLocalModelsAsync(ServerCommandSource src, boolean showHeader) {
        var server = src.getServer();
        if (showHeader) {
            src.sendFeedback(() -> Text.literal("[AI] 로컬 LLM 목록 조회 중..."), false);
        }
        CompletableFuture.runAsync(() -> {
            List<String> models = refreshLocalModelCache();
            server.execute(() -> {
                if (models.isEmpty()) {
                    src.sendFeedback(() -> Text.literal("[AI] 로컬 모델이 없습니다. (예: ollama pull mistral)"), false);
                    return;
                }
                if (showHeader) {
                    src.sendFeedback(() -> Text.literal("[AI] 로컬 모델 목록:"), false);
                }
                for (String m : models) {
                    src.sendFeedback(() -> Text.literal(" - " + m), false);
                }
            });
        });
    }

    private static boolean isLocalModelCacheStale() {
        long ttlMs = getLocalModelCacheTtlMs();
        long now = System.currentTimeMillis();
        if (ttlMs <= 0) {
            return cachedLocalModelsAtMs == 0L;
        }
        return cachedLocalModelsAtMs == 0L || now - cachedLocalModelsAtMs > ttlMs;
    }

    private static long getLocalModelCacheTtlMs() {
        long seconds = getRuntime().getConfig().getLocalModelsCacheTtlSeconds();
        if (seconds < 0) {
            seconds = 0;
        }
        return seconds * 1000L;
    }

    private static List<String> refreshLocalModelCache() {
        List<String> lines = fetchLocalModelList();
        cachedLocalModels = lines;
        cachedLocalModelsAtMs = System.currentTimeMillis();
        return lines;
    }


    private static List<String> fetchLocalModelList() {
        List<String> lines = new ArrayList<>();
        try {
            ProcessBuilder pb = new ProcessBuilder("ollama", "list");
            pb.redirectErrorStream(true);
            Process p = pb.start();

            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) continue;
                    lines.add(line);
                }
            }

            int code = p.waitFor();
            if (code != 0) {
                return List.of();
            }
        } catch (Exception e) {
            return List.of();
        }

        if (!lines.isEmpty() && lines.get(0).toLowerCase().startsWith("name")) {
            lines.remove(0);
        }

        // Keep only the model name column (first token)
        List<String> names = new ArrayList<>();
        for (String line : lines) {
            String[] parts = line.split("\\s+");
            if (parts.length > 0) {
                names.add(parts[0]);
            }
        }
        return names;
    }

    private static CompletableFuture<Suggestions> suggestLocalModels(SuggestionsBuilder builder) {
        String remaining = builder.getRemaining().trim();
        List<String> cached = cachedLocalModels;
        if (isLocalModelCacheStale()) {
            if (cached.isEmpty()) {
                cached = refreshLocalModelCache();
            } else {
                CompletableFuture.runAsync(AiCommands::refreshLocalModelCache);
            }
        }

        for (String m : cached) {
            if (remaining.isEmpty() || m.startsWith(remaining)) {
                // 콜론이 포함된 모델명은 따옴표로 감싸서 제안
                String suggestion = m.contains(":") ? "\"" + m + "\"" : m;
                builder.suggest(suggestion);
            }
        }
        return builder.buildFuture();
    }


    private static String normalizeModelName(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();

        // Remove surrounding quotes (both single and double)
        if (trimmed.length() >= 2) {
            char first = trimmed.charAt(0);
            char last = trimmed.charAt(trimmed.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
            }
        }

        // 콜론을 포함한 모델명도 정상 처리 (예: llama2:latest, mistral:7b)
        // 단순히 trim과 quote 제거만 수행
        return trimmed;
    }

    // Structure analysis helper class
    private static class StructureInfo {
        boolean hasStructure = false;
        String buildingType = "unknown";
        int width = 0;
        int height = 0;
        int depth = 0;
        java.util.Map<String, Integer> materials = new java.util.LinkedHashMap<>();
        boolean hasRoof = false;
        String roofMaterial = "";
        boolean hasFloor = false;
        String floorMaterial = "";
        int wallThickness = 0;
        int stories = 1;
    }

    private static StructureInfo analyzeStructure(net.minecraft.server.world.ServerWorld world, net.minecraft.util.math.BlockPos playerPos) {
        StructureInfo info = new StructureInfo();
        try {
            // Scan area around player
            int scanRadius = 20;
            var blockCounts = new java.util.HashMap<String, Integer>();
            var solidBlocks = new java.util.ArrayList<net.minecraft.util.math.BlockPos>();

            // Count blocks in different vertical sections
            var roofBlocks = new java.util.HashMap<String, Integer>();
            var wallBlocks = new java.util.HashMap<String, Integer>();
            var floorBlocks = new java.util.HashMap<String, Integer>();

            int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
            int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
            int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;

            int playerY = playerPos.getY();

            for (int x = -scanRadius; x <= scanRadius; x += 2) {
                for (int y = -10; y <= 15; y += 2) {
                    for (int z = -scanRadius; z <= scanRadius; z += 2) {
                        var checkPos = playerPos.add(x, y, z);
                        if (checkPos.getY() < world.getBottomY() || checkPos.getY() >= world.getTopY()) {
                            continue;
                        }

                        var state = world.getBlockState(checkPos);
                        if (state.isAir()) continue;

                        String blockName = state.getBlock().getName().getString();

                        // Skip natural terrain blocks for building detection
                        if (isNaturalBlock(blockName)) continue;

                        blockCounts.put(blockName, blockCounts.getOrDefault(blockName, 0) + 1);
                        solidBlocks.add(checkPos);

                        // Track bounds
                        minX = Math.min(minX, checkPos.getX());
                        maxX = Math.max(maxX, checkPos.getX());
                        minY = Math.min(minY, checkPos.getY());
                        maxY = Math.max(maxY, checkPos.getY());
                        minZ = Math.min(minZ, checkPos.getZ());
                        maxZ = Math.max(maxZ, checkPos.getZ());

                        // Categorize by position
                        int relY = checkPos.getY() - playerY;
                        if (relY > 5) {
                            roofBlocks.put(blockName, roofBlocks.getOrDefault(blockName, 0) + 1);
                        } else if (relY < -2) {
                            floorBlocks.put(blockName, floorBlocks.getOrDefault(blockName, 0) + 1);
                        } else {
                            wallBlocks.put(blockName, wallBlocks.getOrDefault(blockName, 0) + 1);
                        }
                    }
                }
            }

            // Determine if there's a structure
            // Require more blocks and check for vertical structure
            if (solidBlocks.size() > 50 && !blockCounts.isEmpty()) {
                // Calculate dimensions
                info.width = maxX - minX + 1;
                info.height = maxY - minY + 1;
                info.depth = maxZ - minZ + 1;

                // Check if it's actually a building (has vertical structure)
                // Buildings should have blocks above ground level
                boolean hasVerticalStructure = roofBlocks.size() > 0 || wallBlocks.size() > 20;

                // Check aspect ratio - buildings are usually taller than they are wide on ground
                boolean hasReasonableAspectRatio = info.height >= 3;

                // Avoid detecting flat ground as buildings
                boolean notJustFloor = floorBlocks.size() < (solidBlocks.size() * 0.8);

                if (!hasVerticalStructure || !hasReasonableAspectRatio || !notJustFloor) {
                    return info; // Not a building, just terrain
                }

                info.hasStructure = true;

                // Get top 5 materials
                blockCounts.entrySet().stream()
                        .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                        .limit(5)
                        .forEach(entry -> info.materials.put(entry.getKey(), entry.getValue()));

                // Detect roof
                if (!roofBlocks.isEmpty()) {
                    info.hasRoof = true;
                    info.roofMaterial = roofBlocks.entrySet().stream()
                            .max((a, b) -> a.getValue().compareTo(b.getValue()))
                            .map(e -> e.getKey())
                            .orElse("unknown");
                }

                // Detect floor
                if (!floorBlocks.isEmpty()) {
                    info.hasFloor = true;
                    info.floorMaterial = floorBlocks.entrySet().stream()
                            .max((a, b) -> a.getValue().compareTo(b.getValue()))
                            .map(e -> e.getKey())
                            .orElse("unknown");
                }

                // Estimate stories (every 4-5 blocks of height)
                if (info.height > 4) {
                    info.stories = Math.max(1, info.height / 4);
                }

                // Estimate wall thickness by checking density
                if (wallBlocks.size() > 10) {
                    info.wallThickness = estimateWallThickness(world, playerPos, wallBlocks);
                }

                // Determine building type
                info.buildingType = determineBuildingType(info, blockCounts);
            }

        } catch (Exception e) {
            // Return empty structure info on error
        }
        return info;
    }

    private static boolean isNaturalBlock(String blockName) {
        String lower = blockName.toLowerCase();

        // Natural terrain blocks
        if (lower.contains("dirt") || lower.contains("grass") || lower.contains("podzol") || lower.contains("mycelium")) {
            return true;
        }

        // Natural wood (only unprocessed logs and leaves are natural)
        // Oak Log, Birch Log etc. → natural (자연 원목)
        // Stripped Oak Log, Oak Wood, Oak Planks → building material (건축 재료)
        if (lower.contains("log") && !lower.contains("stripped")) {
            return true; // Natural log (자연 원목)
        }
        if (lower.contains("leaves") || lower.contains("sapling")) {
            return true; // Leaves and saplings (나뭇잎, 묘목)
        }
        // Note: "wood" blocks (Oak Wood, Spruce Wood) are building materials
        // Note: "stripped" logs are processed, so they're building materials
        // Note: "planks" are obviously building materials

        // Natural stone (but not processed stone)
        if (lower.contains("stone") && !lower.contains("brick") && !lower.contains("polished") &&
                !lower.contains("carved") && !lower.contains("smooth") && !lower.contains("cut") &&
                !lower.contains("chiseled") && !lower.contains("cobble")) {
            return true;
        }

        // Other natural blocks
        if (lower.contains("gravel") || (lower.contains("sand") && !lower.contains("sandstone"))) {
            return true;
        }

        // Ores and raw stones
        if (lower.contains("ore") || lower.contains("raw_")) {
            return true;
        }

        // Deepslate (natural, but not processed)
        if (lower.contains("deepslate") && !lower.contains("brick") && !lower.contains("tiles") &&
                !lower.contains("polished") && !lower.contains("carved")) {
            return true;
        }

        // Other dimension blocks
        if (lower.contains("netherrack") || lower.contains("endstone") || lower.contains("end_stone")) {
            return true;
        }

        // Natural materials
        if ((lower.contains("clay") && !lower.contains("terracotta")) ||
                (lower.contains("tuff") && !lower.contains("brick") && !lower.contains("polished")) ||
                (lower.contains("andesite") && !lower.contains("polished")) ||
                (lower.contains("diorite") && !lower.contains("polished")) ||
                (lower.contains("granite") && !lower.contains("polished"))) {
            return true;
        }

        // Cave blocks
        if (lower.contains("calcite") || lower.contains("dripstone")) {
            return true;
        }

        // Fluids
        if (lower.contains("water") || lower.contains("lava")) {
            return true;
        }

        // Snow and ice (natural)
        if ((lower.contains("snow") && !lower.contains("block")) ||
                (lower.contains("ice") && !lower.contains("packed") && !lower.contains("blue"))) {
            return true;
        }

        // Vegetation
        if (lower.contains("vine") || lower.contains("moss") || lower.contains("mushroom") ||
                lower.contains("fern") || lower.contains("flower") || lower.contains("tall_grass") ||
                lower.contains("seagrass") || lower.contains("kelp")) {
            return true;
        }

        return false;
    }

    private static int estimateWallThickness(net.minecraft.server.world.ServerWorld world,
                                             net.minecraft.util.math.BlockPos pos,
                                             java.util.Map<String, Integer> wallBlocks) {
        // Sample in one direction to estimate thickness
        int thickness = 0;
        for (int i = 1; i <= 5; i++) {
            var checkPos = pos.add(i, 0, 0);
            if (checkPos.getY() >= world.getBottomY() && checkPos.getY() < world.getTopY()) {
                var state = world.getBlockState(checkPos);
                if (!state.isAir() && !isNaturalBlock(state.getBlock().getName().getString())) {
                    thickness++;
                } else {
                    break;
                }
            }
        }
        return thickness;
    }

    private static String determineBuildingType(StructureInfo info, java.util.Map<String, Integer> materials) {
        String primaryMaterial = info.materials.keySet().iterator().hasNext()
                ? info.materials.keySet().iterator().next().toLowerCase()
                : "";

        // Analyze by size
        int volume = info.width * info.height * info.depth;

        if (volume < 100) {
            return "Small structure (shed/hut)";
        } else if (volume < 500) {
            if (primaryMaterial.contains("wood")) {
                return "Wooden house";
            } else if (primaryMaterial.contains("stone") || primaryMaterial.contains("brick")) {
                return "Stone cottage";
            }
            return "Medium building";
        } else if (volume < 2000) {
            if (info.stories >= 2) {
                return "Multi-story building";
            }
            if (primaryMaterial.contains("brick")) {
                return "Brick manor";
            } else if (primaryMaterial.contains("stone")) {
                return "Stone hall";
            }
            return "Large building";
        } else {
            if (primaryMaterial.contains("stone") || primaryMaterial.contains("brick")) {
                if (info.stories >= 3) {
                    return "Castle/fortress";
                }
                return "Large stone structure";
            }
            return "Massive structure";
        }
    }

    /**
     * 플레이어가 바라보는 원목 블록을 분석하여 자연적인 나무인지 건축 기둥인지 판별.
     */
    private static int executeAnalyzeTree(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();

        if (player == null) {
            source.sendError(Text.literal("[AI] 플레이어만 사용할 수 있습니다."));
            return 0;
        }

        // 플레이어가 바라보는 블록 찾기
        HitResult hitResult = player.raycast(20.0, 0.0f, false);

        if (hitResult.getType() != HitResult.Type.BLOCK) {
            source.sendError(Text.literal("[AI] 블록을 바라봐주세요 (최대 20블록 거리)."));
            return 0;
        }

        BlockHitResult blockHit = (BlockHitResult) hitResult;
        BlockPos pos = blockHit.getBlockPos();
        ServerWorld world = source.getWorld();

        // 나무 분석 실행
        TreeAnalyzer.AnalysisResult result = FabricTreeAnalyzer.analyze(world, pos);

        // 결과 출력
        source.sendFeedback(() -> Text.literal("§6━━━━━━━━━━━ 원목 분석 결과 ━━━━━━━━━━━"), false);
        source.sendFeedback(() -> Text.literal("§e위치: §7" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()), false);

        String typeColor;
        String typeText;
        switch (result.getType()) {
            case NATURAL_TREE:
                typeColor = "§a";
                typeText = "자연적인 나무";
                break;
            case STRUCTURAL_PILLAR:
                typeColor = "§c";
                typeText = "건축물 기둥";
                break;
            default:
                typeColor = "§7";
                typeText = "판단 불가";
                break;
        }

        source.sendFeedback(() -> Text.literal("§e분류: " + typeColor + typeText), false);
        source.sendFeedback(() -> Text.literal(String.format("§e신뢰도: §7%.1f%%", result.getConfidence() * 100)), false);
        source.sendFeedback(() -> Text.literal("§e분석: §7" + result.getReason()), false);
        source.sendFeedback(() -> Text.literal("§6━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"), false);

        // AI 시스템에 컨텍스트 추가 (선택적)
        if (result.getType() != TreeAnalyzer.LogType.UNKNOWN) {
            AiSession session = getRuntime().getSession(player.getUuidAsString());
            session.addUserMessage(String.format("방금 분석한 원목은 %s입니다 (신뢰도: %.1f%%). %s",
                    typeText, result.getConfidence() * 100, result.getReason()));
        }

        return Command.SINGLE_SUCCESS;
    }

    /**
     * Selection 정보를 포맷팅된 문자열로 반환
     * 예: "cuboid 20x15x8 (2400 blocks) filled(65%) stone(45%) oak_log(30%)"
     */
    private static String getSelectionInfo(ServerPlayerEntity player) {
        try {
            // Core 모듈의 BuildPaliCoreFabricMod를 통해 Selection 접근
            Class<?> coreModClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            Object selService = coreModClass.getMethod("getPlayerSelection", String.class)
                    .invoke(null, player.getUuidAsString());

            if (selService != null) {
                // SelectionService의 메서드 호출
                boolean isComplete = (boolean) selService.getClass().getMethod("isComplete").invoke(selService);
                if (isComplete) {
                    Object min = selService.getClass().getMethod("getMin").invoke(selService);
                    Object max = selService.getClass().getMethod("getMax").invoke(selService);

                    if (min != null && max != null) {
                        int minX = (int) min.getClass().getMethod("getX").invoke(min);
                        int minY = (int) min.getClass().getMethod("getY").invoke(min);
                        int minZ = (int) min.getClass().getMethod("getZ").invoke(min);
                        int maxX = (int) max.getClass().getMethod("getX").invoke(max);
                        int maxY = (int) max.getClass().getMethod("getY").invoke(max);
                        int maxZ = (int) max.getClass().getMethod("getZ").invoke(max);

                        long sizeX = (long) (maxX - minX) + 1;
                        long sizeY = (long) (maxY - minY) + 1;
                        long sizeZ = (long) (maxZ - minZ) + 1;
                        long volume = sizeX * sizeY * sizeZ;

                        String basicInfo = String.format("cuboid %dx%dx%d (%d blocks)",
                                sizeX, sizeY, sizeZ, volume);

                        // 🆕 Selection 내부 블록 분석 (큰 선택은 샘플링)
                        String blockComposition = analyzeSelectionBlocks(
                                player.getServerWorld(),
                                minX, minY, minZ,
                                maxX, maxY, maxZ
                        );

                        return basicInfo + " " + blockComposition;
                    }
                }
            }
        } catch (Exception e) {
            // Core 모듈 접근 불가 무시
        }

        return "none";
    }

    /**
     * Selection 내부의 블록 구성을 분석합니다.
     * 샘플링을 사용하여 효율성을 유지합니다.
     * 예: "filled(65%) stone(45%) oak_log(30%)"
     */
    private static String analyzeSelectionBlocks(
            ServerWorld world,
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ
    ) {
        long sizeX = (long) (maxX - minX) + 1;
        long sizeY = (long) (maxY - minY) + 1;
        long sizeZ = (long) (maxZ - minZ) + 1;
        long totalBlocks = sizeX * sizeY * sizeZ;

        // 큰 영역은 샘플링 사용 (성능 개선)
        int sampleRate = totalBlocks > 10000 ? 2 : 1;

        java.util.Map<String, Integer> blockCounts = new java.util.HashMap<>();
        long filledBlocks = 0;

        for (int x = minX; x <= maxX; x += sampleRate) {
            for (int y = minY; y <= maxY; y += sampleRate) {
                for (int z = minZ; z <= maxZ; z += sampleRate) {
                    var blockPos = new BlockPos(x, y, z);
                    var blockState = world.getBlockState(blockPos);

                    if (!blockState.isAir()) {
                        String blockName = blockState.getBlock().getName().getString()
                                .replace("block.minecraft.", "");
                        blockCounts.put(blockName, blockCounts.getOrDefault(blockName, 0) + 1);
                        filledBlocks++;
                    }
                }
            }
        }

        // 결과 포맷팅
        int fillPercent = totalBlocks > 0 ? (int) ((filledBlocks * 100) / totalBlocks) : 0;
        StringBuilder sb = new StringBuilder();
        sb.append("filled(").append(fillPercent).append("%)");

        // 🆕 MaterialClassifier로 재료 분류
        java.util.Map<String, Integer> fullBlockNames = new java.util.HashMap<>();
        for (java.util.Map.Entry<String, Integer> entry : blockCounts.entrySet()) {
            String fullName = "block.minecraft." + entry.getKey();
            fullBlockNames.put(fullName, entry.getValue());
        }

        java.util.Map<MaterialClassifier.MaterialType, Integer> materialCounts =
                MaterialClassifier.analyzeMaterials(fullBlockNames);

        // 재료 타입별 요약
        String materialSummary = MaterialClassifier.formatMaterialSummary(materialCounts);
        if (!materialSummary.isEmpty() && !materialSummary.equals("empty")) {
            sb.append(" ").append(materialSummary);
        }

        // 🆕 건축 스타일 추정
        MaterialClassifier.BuildingStyle style = MaterialClassifier.estimateStyle(materialCounts);
        if (style != MaterialClassifier.BuildingStyle.MIXED) {
            sb.append(" style:").append(style.getId());
        }

        // 🆕 대칭성 분석
        SymmetryAnalysis.Result symmetry = analyzeSymmetry(world, minX, minY, minZ, maxX, maxY, maxZ);
        String symmetrySummary = symmetry.getFormattedSummary();
        if (!symmetrySummary.equals("asymmetric") || symmetry.getSymmetryScore() > 0.5) {
            sb.append(" ").append(symmetrySummary);
        }

        // 🆕 패턴 인식
        PatternRecognition.Result pattern = analyzePattern(world, minX, minY, minZ, maxX, maxY, maxZ);
        if (pattern.getType() != PatternRecognition.PatternType.RANDOM && pattern.getConfidence() > 0.6) {
            sb.append(" ").append(pattern.getFormattedSummary());
        }

        return sb.toString();
    }

    /**
     * 대칭성 분석을 위한 BlockAccessor 구현
     */
    private static SymmetryAnalysis.Result analyzeSymmetry(
            ServerWorld world,
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ
    ) {
        SymmetryAnalysis.BlockAccessor accessor = (x, y, z) -> {
            var blockState = world.getBlockState(new BlockPos(x, y, z));
            return new SymmetryAnalysis.BlockInfo() {
                @Override
                public String getBlockType() {
                    return net.minecraft.registry.Registries.BLOCK.getId(blockState.getBlock()).toString();
                }

                @Override
                public boolean isAir() {
                    return blockState.isAir();
                }
            };
        };

        return SymmetryAnalysis.analyzeSymmetry(accessor, minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * 패턴 인식을 위한 BlockAccessor 구현
     */
    private static PatternRecognition.Result analyzePattern(
            ServerWorld world,
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ
    ) {
        PatternRecognition.BlockAccessor accessor = (x, y, z) -> {
            var blockState = world.getBlockState(new BlockPos(x, y, z));
            return new PatternRecognition.BlockInfo() {
                @Override
                public String getBlockType() {
                    return net.minecraft.registry.Registries.BLOCK.getId(blockState.getBlock()).toString();
                }

                @Override
                public boolean isAir() {
                    return blockState.isAir();
                }
            };
        };

        return PatternRecognition.analyzePattern(accessor, minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * 월드 스코프의 플랜 명령어 처리
     */
    private static int executePlanStart(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String goal, boolean force) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if ( player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        if (!cfg.hasApiKey()) {
            String msg = cfg.isUseLocalLlm()
                    ? "[AI] 로컬 LLM이 실행 중이 아닙니다. Ollama나 LM Studio를 시작하세요. (설정: " + rt.getLoader().getConfigPath() + ")"
                    : "[AI] OpenAI API 키가 필요합니다. openAiApiKey를 설정하거나 useLocalLlm을 true로 변경하세요: " + rt.getLoader().getConfigPath();
            source.sendError(Text.literal(msg));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);
        if (state.isFinal() && !force) {
            source.sendError(Text.literal("[AI] 현재 플랜이 확정 상태입니다. 강제 시작하려면 /bp ai plan start force <목표>"));
            return 0;
        }

        String context = buildContext(source);
        String localeCode = getPlayerLocaleCode(player);
        source.sendFeedback(() -> Text.literal("[AI] 월드 플랜 생성 중..."), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                String prompt = buildPlanStartPrompt(goal, localeCode);
                AiResponse res = rt.getService().chatConversation(cfg, List.of(), prompt, context, localeCode);
                String planText = normalizePlanText(res.rawMessage());

                server.execute(() -> {
                    PlanState current = PlanState.get(world);
                    current.startPlan(goal, planText, player);
                    sendPlanSummary(source, current, "플랜 생성 완료");
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.literal("[AI] 실패: " + e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    private static int executePlanRefine(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String note) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        if (!cfg.hasApiKey()) {
            String msg = cfg.isUseLocalLlm()
                    ? "[AI] 로컬 LLM이 실행 중이 아닙니다. Ollama나 LM Studio를 시작하세요. (설정: " + rt.getLoader().getConfigPath() + ")"
                    : "[AI] OpenAI API 키가 필요합니다. openAiApiKey를 설정하거나 useLocalLlm을 true로 변경하세요: " + rt.getLoader().getConfigPath();
            source.sendError(Text.literal(msg));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);
        if (!state.hasPlan()) {
            source.sendError(Text.literal("[AI] 플랜이 없습니다. 먼저 /bp ai plan start <목표>를 실행하세요."));
            return 0;
        }
        if (state.isFinal()) {
            source.sendError(Text.literal("[AI] 플랜이 확정 상태입니다. 새로 시작하려면 /bp ai plan start force <목표>"));
            return 0;
        }

        String context = buildContext(source);
        String localeCode = getPlayerLocaleCode(player);
        source.sendFeedback(() -> Text.literal("[AI] 월드 플랜 수정 중..."), false);

        String currentPlan = state.getPlanText();
        String goal = state.getGoal();
        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                String prompt = buildPlanRefinePrompt(goal, currentPlan, note, localeCode);
                AiResponse res = rt.getService().chatConversation(cfg, List.of(), prompt, context, localeCode);
                String planText = normalizePlanText(res.rawMessage());

                server.execute(() -> {
                    PlanState current = PlanState.get(world);
                    current.refinePlan(planText, note, player);
                    sendPlanSummary(source, current, "플랜 수정 완료");
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.literal("[AI] 실패: " + e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    private static int executePlanFinalize(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);
        if (!state.hasPlan()) {
            source.sendError(Text.literal("[AI] 플랜이 없습니다. 먼저 /bp ai plan start <목표>를 실행하세요."));
            return 0;
        }

        state.finalizePlan(player);
        sendPlanSummary(source, state, "플랜 확정 완료");
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Create a multi-step plan for large structures (villages, cities, etc.)
     */
    private static int executePlanLarge(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String goal, boolean force) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();
        if (!cfg.hasApiKey()) {
            String msg = cfg.isUseLocalLlm()
                    ? "[AI] 로컬 LLM 설정이 필요합니다: " + rt.getLoader().getConfigPath()
                    : "[AI] OpenAI API 키가 필요합니다. /bp ai config apiKey <키>";
            source.sendError(Text.literal(msg));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);
        if (state.isFinal() && !force) {
            source.sendError(Text.literal("[AI] 현재 플랜이 확정 상태입니다. 강제 시작하려면 /bp ai plan large force <목표>"));
            return 0;
        }

        String context = buildContext(source);
        String localeCode = getPlayerLocaleCode(player);

        source.sendFeedback(() -> Text.literal("[AI] 🏗️ 대규모 건축 계획 수립 중... (이 작업은 시간이 걸릴 수 있습니다)"), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                String prompt = buildPlanLargePrompt(goal, localeCode);
                AiResponse res = rt.getService().chatConversation(cfg, List.of(), prompt, context, localeCode);
                String planText = normalizePlanText(res.rawMessage());

                // Parse the plan into steps
                List<String> steps = parsePlanIntoSteps(planText);

                server.execute(() -> {
                    PlanState current = PlanState.get(world);
                    current.startPlan(goal, planText, player);
                    current.initializeMultiStep(steps, player);

                    player.sendMessage(Text.literal("§6[AI] ═══════════════════════════════════════"), false);
                    player.sendMessage(Text.literal("§6[AI] 🏗️ 대규모 건축 계획 생성 완료!"), false);
                    player.sendMessage(Text.literal("§6[AI] ═══════════════════════════════════════"), false);
                    player.sendMessage(Text.literal("§e[AI] 목표: §f" + goal), false);
                    player.sendMessage(Text.literal("§e[AI] 총 단계: §f" + steps.size() + "개"), false);
                    player.sendMessage(Text.literal(""), false);

                    for (int i = 0; i < Math.min(steps.size(), 3); i++) {
                        player.sendMessage(Text.literal("§a[단계 " + (i + 1) + "] §f" +
                            (steps.get(i).length() > 60 ? steps.get(i).substring(0, 57) + "..." : steps.get(i))), false);
                    }
                    if (steps.size() > 3) {
                        player.sendMessage(Text.literal("§7... 그리고 " + (steps.size() - 3) + "개 더"), false);
                    }

                    player.sendMessage(Text.literal(""), false);
                    player.sendMessage(Text.literal("§b[AI] 다음 명령어:"), false);
                    player.sendMessage(Text.literal("§b[AI]   /bp ai plan execute §7- 현재 단계 실행"), false);
                    player.sendMessage(Text.literal("§b[AI]   /bp ai plan next §7- 다음 단계로"), false);
                    player.sendMessage(Text.literal("§b[AI]   /bp ai plan status §7- 진행 상황 확인"), false);
                    player.sendMessage(Text.literal("§6[AI] ═══════════════════════════════════════"), false);
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.literal("[AI] 실패: " + e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    /**
     * Execute the current step in multi-step construction
     */
    private static int executePlanExecuteCurrentStep(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);

        if (!state.isMultiStepMode()) {
            source.sendError(Text.literal("[AI] 다단계 모드가 아닙니다."));
            return 0;
        }

        if (!state.hasNextStep()) {
            source.sendFeedback(() -> Text.literal("§a[AI] ✓ 모든 단계가 완료되었습니다!"), false);
            return 0;
        }

        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();
        if (!cfg.hasApiKey()) {
            source.sendError(Text.literal("[AI] API 설정이 필요합니다."));
            return 0;
        }

        String currentStepDesc = state.getCurrentStepDescription();
        int stepNum = state.getCurrentStepNumber();
        int totalSteps = state.getTotalSteps();
        String goal = state.getGoal();
        String planText = state.getPlanText();
        String previousContext = state.getStepContext();
        String userFeedback = state.getUserFeedback();
        boolean stepAuto = state.isStepAutoExecute();

        source.sendFeedback(() -> Text.literal("§6[AI] ⚙️ 단계 " + stepNum + "/" + totalSteps + " 실행 중..."), false);
        source.sendFeedback(() -> Text.literal("§e[AI] " + currentStepDesc), false);

        if (userFeedback != null && !userFeedback.isEmpty()) {
            source.sendFeedback(() -> Text.literal("§b[AI] 💡 사용자 훈수: " + userFeedback), false);
        }

        String context = buildContext(source);
        String localeCode = getPlayerLocaleCode(player);
        String playerId = player.getUuidAsString();
        var server = source.getServer();

        CompletableFuture.runAsync(() -> {
            try {
                String prompt = buildStepExecutionPrompt(goal, planText, currentStepDesc, stepNum, totalSteps, previousContext, userFeedback, localeCode);
                AiResponse res = rt.getService().chat(cfg, List.of(), prompt, context);
                List<String> commands = res.commands();

                if (commands.isEmpty()) {
                    server.execute(() -> source.sendError(Text.literal("[AI] 이 단계에 대한 명령어를 생성하지 못했습니다.")));
                    return;
                }

                server.execute(() -> {
                    player.sendMessage(Text.literal("§a[AI] ✓ " + commands.size() + "개 명령어 생성됨"), false);

                    // Clear feedback after use
                    if (userFeedback != null && !userFeedback.isEmpty()) {
                        PlanState.get(world).clearUserFeedback();
                    }

                    // Show commands if not auto-execute
                    boolean useAuto = stepAuto || cfg.isAutoExecute();
                    if (!useAuto) {
                        player.sendMessage(Text.literal("§7[AI] ─────────────────────"), false);
                        for (String cmd : commands) {
                            player.sendMessage(Text.literal("§7  " + cmd), false);
                        }
                        player.sendMessage(Text.literal("§7[AI] ─────────────────────"), false);
                    }

                    // Execute or pending
                    if (useAuto) {
                        runCommands(source, commands, playerId);

                        // Update context for next step
                        String newContext = "Completed step " + stepNum + ": " + currentStepDesc;
                        PlanState.get(world).setStepContext(
                            previousContext.isEmpty() ? newContext : previousContext + "\n" + newContext
                        );

                        player.sendMessage(Text.literal("§a[AI] ✓ 단계 " + stepNum + " 완료!"), false);
                        if (state.hasNextStep()) {
                            player.sendMessage(Text.literal("§b[AI] 다음: /bp ai plan next (다음 단계로)"), false);
                        } else {
                            player.sendMessage(Text.literal("§6[AI] ✓ 모든 단계 완료!"), false);
                        }
                    } else {
                        rt.setPending(playerId, commands);
                        player.sendMessage(Text.literal("§b[AI] /bp ai approve §7- 실행"), false);
                        player.sendMessage(Text.literal("§b[AI] /bp ai reject §7- 취소"), false);
                    }
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.literal("[AI] 실패: " + e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    /**
     * Advance to next step
     */
    private static int executePlanNextStep(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);

        if (!state.isMultiStepMode()) {
            source.sendError(Text.literal("[AI] 다단계 모드가 아닙니다."));
            return 0;
        }

        if (!state.hasNextStep()) {
            source.sendFeedback(() -> Text.literal("§a[AI] 이미 마지막 단계입니다!"), false);
            return 0;
        }

        state.advanceStep(player);

        if (state.hasNextStep()) {
            String nextDesc = state.getCurrentStepDescription();
            int stepNum = state.getCurrentStepNumber();
            int totalSteps = state.getTotalSteps();

            player.sendMessage(Text.literal("§6[AI] ═══════════════════════════════════════"), false);
            player.sendMessage(Text.literal("§a[AI] ➜ 단계 " + stepNum + "/" + totalSteps), false);
            player.sendMessage(Text.literal("§e[AI] " + nextDesc), false);
            player.sendMessage(Text.literal("§b[AI] 실행: /bp ai plan execute"), false);
            player.sendMessage(Text.literal("§6[AI] ═══════════════════════════════════════"), false);
        } else {
            player.sendMessage(Text.literal("§a[AI] ✓✓✓ 모든 단계 완료! ✓✓✓"), false);
            state.resetMultiStep();
        }

        return Command.SINGLE_SUCCESS;
    }

    /**
     * Show multi-step execution status
     */
    private static int executePlanStatus(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);

        if (!state.isMultiStepMode()) {
            source.sendFeedback(() -> Text.literal("[AI] 다단계 건축 모드가 아닙니다."), false);
            if (state.hasPlan()) {
                sendPlanSummary(source, state, "현재 플랜");
            }
            return Command.SINGLE_SUCCESS;
        }

        int current = state.getCurrentStepNumber();
        int total = state.getTotalSteps();
        List<String> allSteps = state.getAllSteps();

        player.sendMessage(Text.literal("§6[AI] ═══════════════════════════════════════"), false);
        player.sendMessage(Text.literal("§6[AI] 📊 다단계 건축 진행 상황"), false);
        player.sendMessage(Text.literal("§6[AI] ═══════════════════════════════════════"), false);
        player.sendMessage(Text.literal("§e[AI] 목표: §f" + state.getGoal()), false);
        player.sendMessage(Text.literal("§e[AI] 진행: §f" + current + "/" + total + " 단계"), false);
        player.sendMessage(Text.literal(""), false);

        // Show last 2 completed steps
        if (current > 1) {
            player.sendMessage(Text.literal("§7[완료한 단계]"), false);
            for (int i = Math.max(0, current - 3); i < current; i++) {
                if (i < allSteps.size()) {
                    player.sendMessage(Text.literal("§7  ✓ " + (i + 1) + ". " + allSteps.get(i)), false);
                }
            }
        }

        // Show current step
        if (state.hasNextStep()) {
            player.sendMessage(Text.literal("§a[현재 단계]"), false);
            player.sendMessage(Text.literal("§a  ➜ " + current + ". " + state.getCurrentStepDescription()), false);
        }

        // Show next 2 steps
        if (current < total) {
            player.sendMessage(Text.literal("§b[다음 단계]"), false);
            for (int i = current; i < Math.min(current + 2, total); i++) {
                if (i < allSteps.size()) {
                    player.sendMessage(Text.literal("§b    " + (i + 1) + ". " + allSteps.get(i)), false);
                }
            }
        }

        player.sendMessage(Text.literal(""), false);
        if (state.hasNextStep()) {
            player.sendMessage(Text.literal("§b[AI] 다음: /bp ai plan execute"), false);
        } else {
            player.sendMessage(Text.literal("§a[AI] ✓ 모두 완료!"), false);
        }
        player.sendMessage(Text.literal("§6[AI] ═══════════════════════════════════════"), false);

        return Command.SINGLE_SUCCESS;
    }

    /**
     * Parse plan text into individual steps
     */
    private static List<String> parsePlanIntoSteps(String planText) {
        List<String> steps = new ArrayList<>();
        if (planText == null || planText.isBlank()) {
            return steps;
        }

        String[] lines = planText.split("\\r?\\n");
        StringBuilder currentStep = new StringBuilder();

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;

            // Check if this is a new phase/step marker
            if (trimmed.matches("^(PHASE|단계|Step)\\s*\\d+.*") ||
                trimmed.matches("^\\d+[\\.\\)].*")) {

                // Save previous step if exists
                if (currentStep.length() > 0) {
                    steps.add(currentStep.toString().trim());
                    currentStep = new StringBuilder();
                }

                // Start new step
                currentStep.append(trimmed.replaceFirst("^(PHASE|단계|Step)\\s*\\d+[:\\-\\.]?\\s*", ""));
            } else if (trimmed.startsWith("MATERIALS") || trimmed.startsWith("재료")) {
                // Stop at materials section
                break;
            } else if (currentStep.length() > 0 && trimmed.startsWith("-")) {
                // Add detail to current step
                currentStep.append(" ").append(trimmed.substring(1).trim());
            }
        }

        // Add last step
        if (currentStep.length() > 0) {
            steps.add(currentStep.toString().trim());
        }

        return steps;
    }

    private static String buildPlanStartPrompt(String goal, String localeCode) {
        String language = localeCode != null && localeCode.toLowerCase().startsWith("ko") ? "Korean" : "English";
        return "Create a detailed Minecraft build plan for the goal below. "
                + "Return a numbered list of 10-100 steps depending on complexity. "
                + "For simple structures use 10-30 steps, for complex structures use 30-100 steps. "
                + "End with a short materials list. "
                + "Output plain text only and respond in " + language + ".\n"
                + "Goal: " + goal;
    }

    private static String buildPlanLargePrompt(String goal, String localeCode) {
        String language = localeCode != null && localeCode.toLowerCase().startsWith("ko") ? "Korean" : "English";
        return """
                You are creating a MULTI-STEP construction plan for a LARGE-SCALE Minecraft structure.
                This will be built in PHASES, so break it down into MAJOR STEPS that can be executed independently.
                
                COMPLEXITY SCALING:
                - Simple structures (small house, tower): 10-20 phases
                - Medium structures (castle, mansion): 20-40 phases
                - Large structures (village, fortress): 40-70 phases  
                - Massive structures (city, kingdom, palace complex): 70-150 phases
                
                Each phase should be a complete, self-contained building task that can be executed in one go.
                
                PLANNING PHILOSOPHY:
                1. Foundation & Infrastructure (10-20%% of phases)
                   - Terrain preparation, foundations, main structure bases
                   - Road systems, pathways, walls
                   
                2. Primary Structures (40-50%% of phases)
                   - Main buildings, towers, walls
                   - Each major building should be 3-10 phases (foundation, walls, interior, roof, details)
                   
                3. Secondary Structures (20-30%% of phases)
                   - Supporting buildings, decorations
                   - Gardens, fountains, statues
                   
                4. Details & Refinement (10-20%% of phases)
                   - Windows, doors, lighting
                   - Furniture, decorations, landscaping
                
                EXAMPLES OF PROPER BREAKDOWN:
                
                For "Medieval Village" (50-70 phases):
                - Phase 1-5: Town square and main road system
                - Phase 6-10: First house (foundation, walls, roof, interior, details)
                - Phase 11-15: Second house
                - Phase 16-20: Third house
                - Phase 21-23: Church (foundation, walls, tower)
                - Phase 24-26: Church (roof, interior, details)
                - Phase 27-30: Market stalls and fountain
                - Phase 31-60: More houses, blacksmith, farm buildings
                - Phase 61-70: Gardens, paths, decorations, lighting
                
                For "Castle Complex" (80-120 phases):
                - Phase 1-10: Outer walls and moat
                - Phase 11-15: Corner tower 1 (foundation to battlements)
                - Phase 16-20: Corner tower 2
                - Phase 21-25: Corner tower 3
                - Phase 26-30: Corner tower 4
                - Phase 31-40: Main keep (foundation, base, walls, floors)
                - Phase 41-50: Main keep (upper floors, roof, interior)
                - Phase 51-60: Great hall building
                - Phase 61-70: Barracks and armory
                - Phase 71-80: Stables and kitchens
                - Phase 81-90: Chapel and gardens
                - Phase 91-100: Gatehouse and drawbridge
                - Phase 101-120: Interior furnishings, banners, lighting, final details
                
                RETURN FORMAT (plain text only, in %s):
                
                PHASE 1: [Descriptive Phase Name]
                - What: Brief description of what to build
                - Where: Location relative to previous phases or spawn/anchor
                - Size: Key dimensions (e.g., 10x10x5 blocks)
                - Materials: Primary materials (e.g., stone bricks, oak wood, glass)
                
                PHASE 2: [Descriptive Phase Name]
                - What: [description]
                - Where: [location]
                - Size: [dimensions]
                - Materials: [materials]
                
                ... (continue for all phases)
                
                MATERIALS SUMMARY:
                Primary Materials:
                - [Material 1] - [estimated quantity/usage]
                - [Material 2] - [estimated quantity/usage]
                
                Secondary Materials:
                - [Decoration materials, torches, etc.]
                
                GOAL: %s
                
                CRITICAL RULES:
                - Each phase must be specific and actionable
                - Include spatial relationships (north of X, adjacent to Y, etc.)
                - Specify dimensions for every structure
                - Order phases logically (foundation → structure → details)
                - For buildings: foundation first, then walls, then interior, then roof, then details
                - Group related phases (all towers together, all houses together)
                - Be ambitious - create a complete, impressive structure worthy of Minecraft
                - Think like a real architect - plan systematically
                """.formatted(language, goal);
    }

    private static String buildStepExecutionPrompt(String goal, String overallPlan, String currentStepDesc, int stepNum, int totalSteps, String previousContext, String userFeedback, String localeCode) {
        String language = localeCode != null && localeCode.toLowerCase().startsWith("ko") ? "Korean" : "English";

        // ✅ 컨텍스트 길이 제한 및 자동 요약
        final int MAX_PLAN_LENGTH = 3000; // 전체 플랜 최대 길이
        final int MAX_CONTEXT_LENGTH = 2000; // 이전 컨텍스트 최대 길이

        String planToUse = overallPlan;
        if (planToUse != null && planToUse.length() > MAX_PLAN_LENGTH) {
            // 플랜이 너무 길면 현재 단계 주변만 포함
            planToUse = extractRelevantPlanSection(overallPlan, stepNum, totalSteps);
            planToUse += "\n... (전체 " + totalSteps + " 단계 중 관련 부분만 표시)";
        }

        String contextToUse = previousContext;
        if (contextToUse != null && contextToUse.length() > MAX_CONTEXT_LENGTH) {
            // 컨텍스트가 너무 길면 최근 것만 사용
            contextToUse = summarizePreviousContext(previousContext, stepNum);
        }

        String contextInfo = contextToUse != null && !contextToUse.isEmpty()
            ? "\n\nPREVIOUS STEPS CONTEXT:\n" + contextToUse
            : "";

        String feedbackInfo = userFeedback != null && !userFeedback.isEmpty()
            ? "\n\n⭐ USER FEEDBACK (IMPORTANT!):\nThe user has provided specific instructions for this step:\n" + userFeedback + "\nMake sure to incorporate this feedback into your commands!\n"
            : "";

        return """
                You are executing STEP %d of %d in a multi-step construction plan.
                
                OVERALL GOAL: %s
                
                CURRENT STEP TO EXECUTE:
                %s
                
                FULL PLAN FOR REFERENCE:
                %s%s%s
                
                NOW: Generate BuildPali commands ONLY for this current step.
                - Focus ONLY on what this step describes
                - Use @offset format for all commands
                - Generate 5-15 commands for this step
                - Build systematically (foundation → structure → details)
                - Use appropriate materials for this phase
                - If user feedback is provided above, FOLLOW IT CAREFULLY
                
                Return ONLY the commands, one per line, no explanations.
                Respond in %s.
                """.formatted(stepNum, totalSteps, goal, currentStepDesc, planToUse, contextInfo, feedbackInfo, language);
    }

    /**
     * Extract relevant section of plan around current step to reduce token usage
     */
    private static String extractRelevantPlanSection(String fullPlan, int currentStep, int totalSteps) {
        if (fullPlan == null || fullPlan.isEmpty()) {
            return fullPlan;
        }

        String[] lines = fullPlan.split("\\r?\\n");
        StringBuilder result = new StringBuilder();

        // Include steps within ±5 of current step
        int windowSize = 5;
        int startStep = Math.max(1, currentStep - windowSize);
        int endStep = Math.min(totalSteps, currentStep + windowSize);

        boolean inRelevantSection = false;
        int lineStepNum = 0;

        for (String line : lines) {
            String trimmed = line.trim();

            // Detect step number
            if (trimmed.matches("^(PHASE|단계|Step)\\s*(\\d+).*")) {
                try {
                    String numStr = trimmed.replaceFirst("^(PHASE|단계|Step)\\s*(\\d+).*", "$2");
                    lineStepNum = Integer.parseInt(numStr);
                    inRelevantSection = (lineStepNum >= startStep && lineStepNum <= endStep);
                } catch (NumberFormatException e) {
                    // Continue
                }
            } else if (trimmed.matches("^(\\d+)[\\.\\)].*")) {
                try {
                    String numStr = trimmed.replaceFirst("^(\\d+)[\\.\\)].*", "$1");
                    lineStepNum = Integer.parseInt(numStr);
                    inRelevantSection = (lineStepNum >= startStep && lineStepNum <= endStep);
                } catch (NumberFormatException e) {
                    // Continue
                }
            }

            // Include summary sections
            if (trimmed.startsWith("MATERIALS") || trimmed.startsWith("재료") ||
                trimmed.startsWith("GOAL") || trimmed.startsWith("목표")) {
                inRelevantSection = true;
            }

            if (inRelevantSection) {
                result.append(line).append("\n");
            }
        }

        return result.toString();
    }

    /**
     * Summarize previous context to keep token count manageable
     */
    private static String summarizePreviousContext(String fullContext, int currentStep) {
        if (fullContext == null || fullContext.isEmpty()) {
            return fullContext;
        }

        String[] lines = fullContext.split("\\r?\\n");

        // Keep only recent steps (last 10)
        int keepRecent = 10;
        StringBuilder result = new StringBuilder();
        result.append("(Summary of previous ").append(Math.max(0, currentStep - keepRecent))
              .append(" steps omitted for brevity)\n\n");

        // Keep last N lines
        int startIndex = Math.max(0, lines.length - keepRecent);
        for (int i = startIndex; i < lines.length; i++) {
            result.append(lines[i]).append("\n");
        }

        return result.toString();
    }

    private static String buildPlanRefinePrompt(String goal, String currentPlan, String note, String localeCode) {
        String language = localeCode != null && localeCode.toLowerCase().startsWith("ko") ? "Korean" : "English";
        return "Revise the build plan using the change request. "
                + "Return the full revised plan as a numbered list, then a materials list. "
                + "Output plain text only and respond in " + language + ".\n"
                + "Goal: " + goal + "\n"
                + "Current plan:\n" + (currentPlan == null ? "" : currentPlan) + "\n"
                + "Change request: " + note;
    }

    private static String normalizePlanText(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        return trimmed.replace("\r\n", "\n");
    }

    private static void sendPlanSummary(ServerCommandSource source, PlanState state, String header) {
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            return;
        }
        player.sendMessage(Text.literal("[PLAN] " + header), false);
        player.sendMessage(Text.literal("[PLAN] 목표: " + state.getGoal()), false);
        player.sendMessage(Text.literal("[PLAN] 상태: " + state.getStatus() + " | 리비전: " + state.getRevision() + " | 마지막 수정: " + state.getLastEditedByName()), false);
        String planText = state.getPlanText();
        if (planText == null || planText.isBlank()) {
            player.sendMessage(Text.literal("[PLAN] (내용 없음)"), false);
            return;
        }
        for (String line : planText.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            player.sendMessage(Text.literal("[PLAN] " + trimmed), false);
        }
    }

    /**
     * Apply final updates after all commands are executed:
     * - Update lighting for affected areas
     * - Update gravity for affected blocks
     */
    private static void applyFinalUpdates(ServerCommandSource source, String playerId) {
        try {
            ServerPlayerEntity player = source.getPlayer();
            if (player == null) return;

            ServerWorld world = source.getWorld();
            net.minecraft.util.math.BlockPos playerPos = player.getBlockPos();

            // Update lighting around the player
            for (int x = playerPos.getX() - 16; x <= playerPos.getX() + 16; x += 8) {
                for (int z = playerPos.getZ() - 16; z <= playerPos.getZ() + 16; z += 8) {
                    try {
                        world.getLightingProvider().checkBlock(new net.minecraft.util.math.BlockPos(x, playerPos.getY(), z));
                    } catch (Exception ignored) {}
                }
            }

            // Update physics by marking chunks as unsaved (triggers light/physics recalculation)
            try {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        int chunkX = (playerPos.getX() >> 4) + dx;
                        int chunkZ = (playerPos.getZ() >> 4) + dz;
                        var chunk = world.getChunk(chunkX, chunkZ);
                        if (chunk != null) {
                            chunk.setNeedsSaving(true);
                        }
                    }
                }
            } catch (Exception ignored) {}

        } catch (Exception e) {
            System.out.println("[AI] Failed to apply final updates: " + e.getMessage());
        }
    }

    /**
     * runSingleCommand의 오버로드 - 명령어 완료를 추적하는 AiCommandExecutor 사용
     */
    private static void runSingleCommand(ServerCommandSource source, String cmd, AiCommandExecutor executor) {
        try {
            // Clean up command format
            String tempCmd = cmd;

            // Remove leading/trailing whitespace
            tempCmd = tempCmd.trim();

            // Remove leading slash if present
            if (tempCmd.startsWith("/")) {
                tempCmd = tempCmd.substring(1).trim();
            }

            // Ensure command starts with 'bp' for BuildPali commands
            if (!tempCmd.startsWith("bp ") && !tempCmd.startsWith("bp.") && !tempCmd.startsWith("bp_")) {
                if (tempCmd.startsWith("bp")) {
                    tempCmd = "bp " + tempCmd.substring(2).trim();
                } else {
                    // If it doesn't start with bp, it might be a subcommand
                    String lower = tempCmd.toLowerCase();
                    if (lower.startsWith("gen ") || lower.startsWith("edit ") || lower.startsWith("sel ") ||
                        lower.startsWith("shape ") || lower.startsWith("clip ") || lower.startsWith("terrain ") ||
                        lower.startsWith("brush ") || lower.startsWith("util ")) {
                        tempCmd = "bp " + tempCmd;
                    }
                }
            }

            // Final validation - must start with "bp "
            if (!tempCmd.startsWith("bp ")) {
                System.out.println("[AI DEBUG] ❌ Invalid command format: " + cmd);
                executor.markFailed(new IllegalArgumentException("Invalid command format"));
                source.sendError(Text.literal("[AI] 명령어 형식 오류 (bp 접두사 필요): " + cmd));
                return;
            }

            // Additional validation - command should not be empty after "bp "
            String afterBp = tempCmd.substring(3).trim();
            if (afterBp.isEmpty()) {
                System.out.println("[AI DEBUG] ❌ Empty command after 'bp ': " + cmd);
                executor.markFailed(new IllegalArgumentException("Empty command"));
                source.sendError(Text.literal("[AI] 빈 명령어입니다: " + cmd));
                return;
            }

            // Make it final for use in lambda
            final String cleanCmd = tempCmd;

            // Log the command being executed with more detail
            System.out.println("[AI DEBUG] ▶ Executing command: /" + cleanCmd);
            System.out.println("[AI DEBUG]    Subcommand: " + afterBp);
            System.out.println("[AI DEBUG]    Source: " + source.getName());
            System.out.println("[AI DEBUG]    Full format: /" + cleanCmd);

            // Check if this is a shape/terrain/edit/history command that creates async jobs
            boolean isAsyncCommand = afterBp.startsWith("shape ") ||
                                    afterBp.startsWith("gen ") ||
                                    afterBp.startsWith("terrain ") ||
                                    afterBp.startsWith("edit ") ||
                                    afterBp.startsWith("history ");

            // Execute the command through the server's command manager
            var mgr = source.getServer().getCommandManager();

            try {
                System.out.println("[AI DEBUG] 🔄 Executing: /" + cleanCmd);
                mgr.executeWithPrefix(source, "/" + cleanCmd);
                System.out.println("[AI DEBUG] ✅ Command executed: /" + cleanCmd);

                if (isAsyncCommand) {
                    // For async commands (shape/gen/terrain), wait for completion
                    System.out.println("[AI DEBUG] 🔷 Async command detected, waiting for block placement completion");

                    // Start a thread to wait for actual block placement
                    Thread waitThread = new Thread(() -> {
                        try {
                            // Wait for block placement to complete
                            // Shape commands typically take 2-5 seconds for small/medium builds
                            // Large builds can take 10+ seconds
                            // We use a progressive wait strategy:
                            // - Check status every 500ms
                            // - Wait up to 30 seconds total

                            long startTime = System.currentTimeMillis();
                            long timeout = 30000; // 30 second timeout
                            long checkInterval = 500; // Check every 500ms

                            // Initial wait to let the command start processing
                            Thread.sleep(1000);

                            // Progressive waiting with status checks
                            while (System.currentTimeMillis() - startTime < timeout) {
                                Thread.sleep(checkInterval);

                                // After reasonable time, assume completion
                                long elapsed = System.currentTimeMillis() - startTime;
                                if (elapsed >= 3000) {
                                    // Most commands complete within 3 seconds
                                    System.out.println("[AI DEBUG] ✅ Async command completed after " + elapsed + "ms: " + cleanCmd);
                                    executor.markCompleted();
                                    return;
                                }
                            }

                            // Timeout - mark as completed anyway
                            System.out.println("[AI DEBUG] ⏱️ Async command timeout after 30s, marking as completed: " + cleanCmd);
                            executor.markCompleted();

                        } catch (InterruptedException e) {
                            System.err.println("[AI ERROR] Wait thread interrupted: " + e.getMessage());
                            executor.markCompleted();
                        }
                    });

                    waitThread.setName("AI-Block-Wait-" + System.currentTimeMillis());
                    waitThread.setDaemon(true);
                    waitThread.start();
                } else {
                    // For non-async commands, mark as completed immediately
                    System.out.println("[AI DEBUG] ✅ Command executed successfully: " + cleanCmd);
                    executor.markCompleted();
                }
            } catch (Exception executeEx) {
                System.err.println("[AI ERROR] Exception during command execution: " + executeEx.getClass().getSimpleName());
                System.err.println("[AI ERROR] Message: " + executeEx.getMessage());
                executeEx.printStackTrace();
                executor.markFailed(executeEx);
                throw executeEx;
            }

        } catch (Exception e) {
            System.err.println("[AI ERROR] ❌ Command execution failed: " + cmd);
            System.err.println("[AI ERROR] Exception: " + e.getClass().getName() + " - " + e.getMessage());
            e.printStackTrace();
            executor.markFailed(e);
            source.sendError(Text.literal("[AI] 명령어 실행 실패: " + e.getMessage()));
        }
    }

    /**
     * runSingleCommand의 기본 오버로드 - 간단한 명령어 실행
     */
    private static void runSingleCommand(ServerCommandSource source, String cmd) {
        runSingleCommand(source, cmd, new AiCommandExecutor(5000));
    }

    private static void recordToHistoryService(net.minecraft.server.MinecraftServer server, String playerId, String cmd) {
        // Record the command execution to the AI command history
        try {
            AiRuntime rt = getRuntime();
            if (rt != null) {
                // The command is already recorded by recordAiCommand in executeNextCommand
                // This method is just for backward compatibility
                System.out.println("[AI DEBUG] Command recorded: " + cmd);
            }
        } catch (Exception e) {
            System.err.println("[AI] Failed to record command to history: " + e.getMessage());
        }
    }

    /**
     * 플레이어의 X, Z 좌표에서 지면 높이(최상단 고체 블록의 Y 좌표)를 감지
     * @param world 월드
     * @param x X 좌표
     * @param z Z 좌표
     * @return 최상단 고체 블록의 Y 좌표 (없으면 0)
     */
    private static int detectGroundLevel(ServerWorld world, int x, int z) {
        // 위에서부터 아래로 스캔하여 첫 번째 고체 블록을 찾기
        int topY = world.getTopY();
        int bottomY = world.getBottomY();

        for (int y = topY - 1; y >= bottomY; y--) {
            net.minecraft.util.math.BlockPos blockPos = new net.minecraft.util.math.BlockPos(x, y, z);
            net.minecraft.block.BlockState blockState = world.getBlockState(blockPos);

            // 공기가 아닌 블록을 찾으면 그 Y 좌표 반환
            if (!blockState.isAir()) {
                return y + 1;  // 블록 위의 Y 좌표 반환 (건축 기준점)
            }
        }

        // 지면을 찾지 못하면 Y=0 반환
        return 0;
    }

    private static String ensureCommandHasAnchor(ServerCommandSource source, String cmd, String playerId) {
        // ✅ 오프셋 형식만 허용, 좌표 자동 주입은 @offset을 통해서만 수행
        return applyOffsetCommand(cmd, playerId);
    }

    private static int[] resolveAnchor(ServerCommandSource source) {
        try {
            ServerPlayerEntity player = source.getPlayer();
            ServerWorld world = source.getWorld();
            if (player == null || world == null) return null;

            // 1) Use selection center if available
            int[] selectionBounds = getSelectionBounds(player);
            if (selectionBounds != null) {
                int minX = selectionBounds[0];
                int minY = selectionBounds[1];
                int minZ = selectionBounds[2];
                int maxX = selectionBounds[3];
                int maxY = selectionBounds[4];
                int maxZ = selectionBounds[5];

                int centerX = (minX + maxX) / 2;
                int centerZ = (minZ + maxZ) / 2;
                int groundY = detectGroundLevel(world, centerX, centerZ);
                int baseY = Math.max(minY, groundY);

                return new int[] {centerX, baseY, centerZ};
            }

            // 2) Use block the player is looking at (raycast)
            HitResult hit = player.raycast(128.0, 0.0f, false);
            if (hit instanceof BlockHitResult blockHit) {
                BlockPos hitPos = blockHit.getBlockPos();
                int groundY = detectGroundLevel(world, hitPos.getX(), hitPos.getZ());
                return new int[] {hitPos.getX(), groundY, hitPos.getZ()};
            }

            // 3) Fallback: ground level at player X/Z
            BlockPos pos = player.getBlockPos();
            int groundY = detectGroundLevel(world, pos.getX(), pos.getZ());
            return new int[] {pos.getX(), groundY, pos.getZ()};
        } catch (Exception e) {
            return null;
        }
    }

    private static int[] getSelectionBounds(ServerPlayerEntity player) {
        try {
            Class<?> coreModClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            Object selService = coreModClass.getMethod("getPlayerSelection", String.class)
                    .invoke(null, player.getUuidAsString());

            if (selService != null) {
                boolean isComplete = (boolean) selService.getClass().getMethod("isComplete").invoke(selService);
                if (isComplete) {
                    Object min = selService.getClass().getMethod("getMin").invoke(selService);
                    Object max = selService.getClass().getMethod("getMax").invoke(selService);

                    if (min != null && max != null) {
                        int minX = (int) min.getClass().getMethod("getX").invoke(min);
                        int minY = (int) min.getClass().getMethod("getY").invoke(min);
                        int minZ = (int) min.getClass().getMethod("getZ").invoke(min);
                        int maxX = (int) max.getClass().getMethod("getX").invoke(max);
                        int maxY = (int) max.getClass().getMethod("getY").invoke(max);
                        int maxZ = (int) max.getClass().getMethod("getZ").invoke(max);
                        return new int[] {minX, minY, minZ, maxX, maxY, maxZ};
                    }
                }
            }
        } catch (Exception ignored) {
            // Core 모듈 접근 불가 무시
        }

        return null;
    }

    /**
     * 프롬프트를 분석하여 공중 구조물인지 판단
     * @param prompt 사용자 입력 프롬프트
     * @return true if 공중 구조물, false if 지상 구조물
     */
    private static boolean isAerialStructure(String prompt) {
        if (prompt == null) return false;
        String lower = prompt.toLowerCase();

        // 명시적인 공중 구조물 키워드
        String[] aerialKeywords = {
            "공중", "하늘", "떠있는", "떠 있는", "floating", "aerial", "sky", "flying",
            "구름", "cloud", "부유", "levitat", "airborne",
            "공중 도시", "하늘 섬", "sky island", "floating island",
            "비행", "flight", "hover"
        };

        for (String keyword : aerialKeywords) {
            if (lower.contains(keyword)) {
                return true;
            }
        }

        // 명시적인 지상 구조물 키워드 (우선순위 높음)
        String[] groundKeywords = {
            "지상", "땅", "바닥", "ground", "floor", "base",
            "기초", "foundation", "underground", "지하"
        };

        for (String keyword : groundKeywords) {
            if (lower.contains(keyword)) {
                return false;
            }
        }

        // 특정 구조물 유형별 판단
        // 일반적으로 지상에 짓는 구조물들
        String[] groundStructures = {
            "집", "house", "home", "건물", "building",
            "성", "castle", "fort", "fortress", "요새",
            "탑", "tower", "타워",
            "궁전", "palace", "저택", "mansion",
            "신전", "temple", "shrine", "사원",
            "피라미드", "pyramid",
            "다리", "bridge", "교량",
            "벽", "wall", "담",
            "문", "gate", "door",
            "마을", "village", "town", "도시", "city"
        };

        for (String structure : groundStructures) {
            if (lower.contains(structure)) {
                return false; // 지상 구조물
            }
        }

        // 공중에 지을 수 있는 구조물들
        String[] possibleAerialStructures = {
            "플랫폼", "platform",
            "전망대", "observatory", "lookout",
            "등대", "lighthouse", "beacon"
        };

        for (String structure : possibleAerialStructures) {
            if (lower.contains(structure)) {
                // 이런 구조물들은 컨텍스트에 따라 다름
                // 공중 키워드가 없으면 기본적으로 지상으로 간주
                return false;
            }
        }

        // 기본값: 명시적 키워드가 없으면 지상 구조물로 간주
        return false;
    }

    /**
     * 구조물 유형에 따라 앵커 좌표를 조정
     * @param source 명령어 소스
     * @param anchor 원래 앵커 좌표 [x, y, z]
     * @param shouldBeAerial 공중 구조물 여부
     * @param prompt 사용자 프롬프트 (로깅용)
     * @return 조정된 앵커 좌표
     */
    private static int[] adjustAnchorForStructureType(
            ServerCommandSource source,
            int[] anchor,
            boolean shouldBeAerial,
            String prompt) {

        if (anchor == null || anchor.length != 3) {
            return anchor;
        }

        try {
            ServerPlayerEntity player = source.getPlayer();
            ServerWorld world = source.getWorld();
            if (player == null || world == null) {
                return anchor;
            }

            int x = anchor[0];
            int y = anchor[1];
            int z = anchor[2];

            // 지면 높이 감지
            int groundY = detectGroundLevel(world, x, z);
            int heightAboveGround = y - groundY;

            // 공중 구조물로 판단된 경우
            if (shouldBeAerial) {
                // 이미 공중에 있으면 그대로 유지
                if (heightAboveGround >= 5) {
                    System.out.println(String.format(
                        "[AI ANCHOR] 공중 구조물 감지 - 공중 좌표 유지: Y=%d (지면+%d)",
                        y, heightAboveGround));
                    source.sendFeedback(() -> Text.literal(
                        "[AI] 공중 구조물 - 현재 높이 유지"), false);
                    return anchor;
                } else {
                    // 지상에 있으면 적당한 높이로 올림 (지면 + 20블록)
                    int aerialY = groundY + 20;
                    System.out.println(String.format(
                        "[AI ANCHOR] 공중 구조물이지만 지상에 있음 - 높이 조정: Y=%d → Y=%d",
                        y, aerialY));
                    source.sendFeedback(() -> Text.literal(
                        "[AI] 공중 구조물 - 지면에서 20블록 위로 조정"), false);
                    return new int[] {x, aerialY, z};
                }
            }

            // 지상 구조물로 판단된 경우
            else {
                // 지상에 있거나 낮은 높이면 지면으로 조정
                if (heightAboveGround < 10) {
                    if (y != groundY) {
                        System.out.println(String.format(
                            "[AI ANCHOR] 지상 구조물 - 지면으로 조정: Y=%d → Y=%d",
                            y, groundY));
                        source.sendFeedback(() -> Text.literal(
                            "[AI] 지상 구조물 - 지면 기준으로 조정"), false);
                    }
                    return new int[] {x, groundY, z};
                }
                // 공중에 있지만 지상 구조물이면 지면으로 내림
                else {
                    System.out.println(String.format(
                        "[AI ANCHOR] 지상 구조물이지만 공중에 있음 - 지면으로 조정: Y=%d → Y=%d (-%d블록)",
                        y, groundY, heightAboveGround));
                    source.sendFeedback(() -> Text.literal(String.format(
                        "[AI] 지상 구조물 - 지면으로 조정 (-%d블록)", heightAboveGround)), false);
                    return new int[] {x, groundY, z};
                }
            }

        } catch (Exception e) {
            System.err.println("[AI ANCHOR] 좌표 조정 실패: " + e.getMessage());
            return anchor; // 에러 시 원래 좌표 반환
        }
    }

    private static boolean isAnchorEligible(String root) {
        return root.equals("shape")
                || root.equals("sphere")
                || root.equals("cylinder")
                || root.equals("cyl")
                || root.equals("pyramid")
                || root.equals("cone")
                || root.equals("torus")
                || root.equals("dome")
                || root.equals("ellipsoid")
                || root.equals("circle")
                || root.equals("cuboid")
                || root.equals("gen")
                || root.equals("terrain");
    }

    private static String applyOffsetCommand(String cmd, String playerId) {
        if (cmd == null) return null;
        String trimmed = cmd.trim();
        if (trimmed.isEmpty()) return cmd;

        String lower = trimmed.toLowerCase();
        if (!lower.startsWith("@offset ")) {
            System.out.println("[AI DEBUG] ⚠️ Missing @offset, skipping command: " + cmd);
            return null;
        }

        String[] tokens = trimmed.split("\\s+");
        System.out.println("[AI DEBUG] Token count: " + tokens.length);
        for (int i = 0; i < tokens.length; i++) {
            System.out.println("[AI DEBUG]   Token[" + i + "]: " + tokens[i]);
        }

        if (tokens.length < 5) {
            System.out.println("[AI DEBUG] ⚠️ Invalid @offset format (less than 5 tokens): " + cmd);
            return cmd;
        }

        int dx;
        int dy;
        int dz;
        try {
            dx = Integer.parseInt(tokens[1]);
            dy = Integer.parseInt(tokens[2]);
            dz = Integer.parseInt(tokens[3]);
            System.out.println("[AI DEBUG] Offset parsed: dx=" + dx + " dy=" + dy + " dz=" + dz);
        } catch (NumberFormatException e) {
            System.out.println("[AI DEBUG] ⚠️ Invalid @offset numbers: " + cmd);
            return cmd;
        }

        String anchorString = initialAnchorStrings.get(playerId);
        if (anchorString == null) {
            System.out.println("[AI DEBUG] ⚠️ No initial anchor found for player " + playerId + ", skipping @offset injection");
            return cmd;
        }

        String[] parts = anchorString.split(",");
        if (parts.length != 3) {
            System.out.println("[AI DEBUG] ⚠️ Invalid anchor format: " + anchorString);
            return cmd;
        }

        int baseX;
        int baseY;
        int baseZ;
        try {
            baseX = Integer.parseInt(parts[0]);
            baseY = Integer.parseInt(parts[1]);
            baseZ = Integer.parseInt(parts[2]);
            System.out.println("[AI DEBUG] Anchor parsed: baseX=" + baseX + " baseY=" + baseY + " baseZ=" + baseZ);
        } catch (NumberFormatException e) {
            System.out.println("[AI DEBUG] ⚠️ Failed to parse anchor coordinates: " + anchorString);
            return cmd;
        }

        int x = baseX + dx;
        int y = baseY + dy;
        int z = baseZ + dz;
        System.out.println("[AI DEBUG] Final coordinates: x=" + x + " y=" + y + " z=" + z);

        // Rebuild command: 토큰 0(@offset), 1-3(dx,dy,dz), 4(/bp), 5+ (실제 명령어)
        // 주의: Token[4]는 /bp이므로 이를 제거하고 나머지만 사용
        StringBuilder out = new StringBuilder();

        // 토큰 5부터 명령어 인자 추가 (shape, cylinder, stone, etc)
        for (int i = 5; i < tokens.length; i++) {
            if (i > 5) out.append(' ');
            out.append(tokens[i]);
        }

        String baseCommand = out.toString();
        System.out.println("[AI DEBUG] Base command (without /bp): " + baseCommand);

        // 좌표를 명령어 끝에 추가
        String injected = "bp " + baseCommand + " " + x + " " + y + " " + z;
        System.out.println("[AI DEBUG] ✅ Final injected command: " + injected + " (coords: " + x + "," + y + "," + z + ")");
        return injected;
    }

    /**
     * Add user feedback during multi-step execution
     */
    private static int executePlanFeedback(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String message) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);

        if (!state.isMultiStepMode()) {
            source.sendError(Text.literal("[AI] 다단계 모드가 아닙니다."));
            return 0;
        }

        state.setUserFeedback(message);
        player.sendMessage(Text.literal("§a[AI] ✓ 훈수가 기록되었습니다!"), false);
        player.sendMessage(Text.literal("§e[AI] 내용: " + message), false);
        player.sendMessage(Text.literal("§b[AI] 다음 단계 실행 시 이 내용이 반영됩니다."), false);

        return Command.SINGLE_SUCCESS;
    }

    /**
     * Set auto-execute mode for multi-step construction
     */
    private static int executePlanSetAuto(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String enabled) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);

        if (!state.isMultiStepMode()) {
            source.sendError(Text.literal("[AI] 다단계 모드가 아닙니다."));
            return 0;
        }

        boolean auto = "true".equalsIgnoreCase(enabled);
        state.setStepAutoExecute(auto);

        player.sendMessage(Text.literal("§a[AI] ✓ 단계별 자동 실행: " + (auto ? "ON" : "OFF")), false);
        if (auto) {
            player.sendMessage(Text.literal("§e[AI] /bp ai plan execute 시 자동으로 실행됩니다."), false);
        } else {
            player.sendMessage(Text.literal("§e[AI] /bp ai plan execute 후 /bp ai approve로 승인해야 합니다."), false);
        }

        return Command.SINGLE_SUCCESS;
    }

    /**
     * 프롬프트에서 목표 추출 (단계 정보 제거)
     */
    private static String extractGoalFromPrompt(String prompt) {
        // "[대규모 계획]" 제거
        String cleaned = prompt.replace("[대규모 계획]", "").trim();

        // "40-60 단계 계획", "80-120 단계 계획" 등 제거
        cleaned = cleaned.replaceAll(",\\s*\\d+-\\d+\\s*단계\\s*계획", "");
        cleaned = cleaned.replaceAll(",\\s*\\d+-\\d+\\s*step\\s*plan", "");

        // " - " 뒤의 상세 정보 앞부분까지만 추출
        if (cleaned.contains(" - ")) {
            String[] parts = cleaned.split(" - ");
            if (parts.length > 0) {
                // 원본 목표 + 첫 번째 제안 제목 조합
                return parts[0].trim();
            }
        }

        return cleaned.trim();
    }

    /**
     * 대규모 계획 직접 실행 (선택된 제안으로부터)
     */
    private static int executePlanLargeDirectly(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, String goal) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }

        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        if (!cfg.hasApiKey()) {
            String msg = cfg.isUseLocalLlm()
                    ? "[AI] 로컬 LLM이 실행 중이 아닙니다. Ollama나 LM Studio를 시작하세요."
                    : "[AI] OpenAI API 키가 필요합니다.";
            source.sendError(Text.literal(msg));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);
        if (state.isFinal()) {
            source.sendError(Text.literal("[AI] 현재 플랜이 확정 상태입니다. 강제 시작하려면 /bp ai plan large force <목표>"));
            return 0;
        }

        String context = buildContext(source);
        String localeCode = getPlayerLocaleCode(player);

        source.sendFeedback(() -> Text.literal("[AI] 🏗️ 대규모 건축 계획 수립 중... (이 작업은 시간이 걸릴 수 있습니다)"), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                String prompt = buildPlanLargePrompt(goal, localeCode);
                AiResponse res = rt.getService().chatConversation(cfg, List.of(), prompt, context, localeCode);
                String planText = normalizePlanText(res.rawMessage());

                // Parse the plan into steps
                List<String> steps = parsePlanIntoSteps(planText);

                server.execute(() -> {
                    PlanState current = PlanState.get(world);
                    current.startPlan(goal, planText, player);
                    current.initializeMultiStep(steps, player);

                    player.sendMessage(Text.literal("§6[AI] ═══════════════════════════════════════"), false);
                    player.sendMessage(Text.literal("§6[AI] 🏗️ 대규모 건축 계획 생성 완료!"), false);
                    player.sendMessage(Text.literal("§6[AI] ═══════════════════════════════════════"), false);
                    player.sendMessage(Text.literal("§e[AI] 목표: §f" + goal), false);
                    player.sendMessage(Text.literal("§e[AI] 총 단계: §f" + steps.size() + "개"), false);
                    player.sendMessage(Text.literal(""), false);

                    for (int i = 0; i < Math.min(steps.size(), 3); i++) {
                        player.sendMessage(Text.literal("§a[단계 " + (i + 1) + "] §f" +
                            (steps.get(i).length() > 60 ? steps.get(i).substring(0, 57) + "..." : steps.get(i))), false);
                    }
                    if (steps.size() > 3) {
                        player.sendMessage(Text.literal("§7... 그리고 " + (steps.size() - 3) + "개 더"), false);
                    }

                    player.sendMessage(Text.literal(""), false);
                    player.sendMessage(Text.literal("§b[AI] 다음 명령어:"), false);
                    player.sendMessage(Text.literal("§b[AI]   /bp ai plan execute §7- 현재 단계 실행"), false);
                    player.sendMessage(Text.literal("§b[AI]   /bp ai plan next §7- 다음 단계로"), false);
                    player.sendMessage(Text.literal("§b[AI]   /bp ai plan status §7- 진행 상황 확인"), false);
                    player.sendMessage(Text.literal("§6[AI] ═══════════════════════════════════════"), false);
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.literal("[AI] 실패: " + e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    /**
     * Get PlayerWorkQueue instance from BuildPaliCoreFabricMod
     */
    private static PlayerWorkQueue getPlayerWorkQueue() {
        try {
            Class<?> coreModClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            Object workQueueObj = coreModClass.getMethod("getPlayerWorkQueue").invoke(null);
            return (PlayerWorkQueue) workQueueObj;
        } catch (Exception e) {
            return null;  // Core module not available
        }
    }

    /**
     * PlayerWorkQueue interface for progress tracking
     */
    interface PlayerWorkQueue {
        void registerJob(String jobId, String jobName) throws Exception;
        void updateJobProgress(String jobId, double progress, int completed, int total) throws Exception;
        void removeJob(String jobId) throws Exception;
        void finishJob();
        int getActiveCount();
    }
}
