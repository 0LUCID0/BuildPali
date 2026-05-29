package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;

import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiConfig;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiResponse;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.PlanState;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiContextSupport;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiPromptSupport;

import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * /bp ai plan ... 명령군 핸들러 (Phase B 9차 분리).
 *
 * <p>이전 완료 (11개):
 * {@link #start} {@link #refine} {@link #finalize_} {@link #large}
 * {@link #executeCurrentStep} {@link #nextStep} {@link #status}
 * {@link #feedback} {@link #setAuto}
 * + {@link #extractGoalFromPrompt} {@link #executeLargeDirectly}
 *
 * <p>의존:
 * <ul>
 *   <li>{@link AiContextSupport#buildContext} — 월드 상태 요약</li>
 *   <li>{@link AiContextSupport#getPlayerLocaleCode} — 응답 언어 결정</li>
 *   <li>{@link AiContextSupport#runCommands} — 단계별 명령 실행 (autoExecute 분기)</li>
 *   <li>{@link AiPromptSupport} — 프롬프트 빌더 4종 + normalizePlanText</li>
 * </ul>
 */
public final class AiPlanHandler {

    private AiPlanHandler() {}

    private static AiRuntime rt() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    // ==================================================================
    // /bp ai plan start [force] <goal>

    public static int start(CommandContext<ServerCommandSource> ctx, String goal, boolean force) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();

        if (!cfg.hasApiKey()) {
            source.sendError(Text.literal(noApiKeyMessage(cfg, r)));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);
        if (state.isFinal() && !force) {
            source.sendError(Text.literal("[AI] 현재 플랜이 확정 상태입니다. 강제 시작하려면 /bp ai plan start force <목표>"));
            return 0;
        }

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);
        source.sendFeedback(() -> Text.literal("[AI] 월드 플랜 생성 중..."), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                String prompt = buildPlanStartPrompt(goal, localeCode);
                AiResponse res = r.getService().chatConversation(cfg, List.of(), prompt, context, localeCode);
                String planText = AiPromptSupport.normalizePlanText(res.rawMessage());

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

    // ==================================================================
    // /bp ai plan refine <note>

    public static int refine(CommandContext<ServerCommandSource> ctx, String note) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();

        if (!cfg.hasApiKey()) {
            source.sendError(Text.literal(noApiKeyMessage(cfg, r)));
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

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);
        source.sendFeedback(() -> Text.literal("[AI] 월드 플랜 수정 중..."), false);

        String currentPlan = state.getPlanText();
        String goal = state.getGoal();
        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                String prompt = AiPromptSupport.buildPlanRefinePrompt(goal, currentPlan, note, localeCode);
                AiResponse res = r.getService().chatConversation(cfg, List.of(), prompt, context, localeCode);
                String planText = AiPromptSupport.normalizePlanText(res.rawMessage());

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

    // ==================================================================
    // /bp ai plan finalize

    /** {@code finalize}는 {@code Object.finalize}와 충돌하므로 trailing underscore 사용. */
    public static int finalize_(CommandContext<ServerCommandSource> ctx) {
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

    // ==================================================================
    // /bp ai plan large [force] <goal>

    /** Create a multi-step plan for large structures (villages, cities, etc.) */
    public static int large(CommandContext<ServerCommandSource> ctx, String goal, boolean force) {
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
                    ? "[AI] 로컬 LLM 설정이 필요합니다: " + r.getLoader().getConfigPath()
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

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);

        source.sendFeedback(() -> Text.literal("[AI] 🏗️ 대규모 건축 계획 수립 중... (이 작업은 시간이 걸릴 수 있습니다)"), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                String prompt = AiPromptSupport.buildPlanLargePrompt(goal, localeCode);
                AiResponse res = r.getService().chatConversation(cfg, List.of(), prompt, context, localeCode);
                String planText = AiPromptSupport.normalizePlanText(res.rawMessage());

                List<String> steps = parsePlanIntoSteps(planText);

                server.execute(() -> {
                    PlanState current = PlanState.get(world);
                    current.startPlan(goal, planText, player);
                    current.initializeMultiStep(steps, player);
                    sendLargePlanIntro(player, goal, steps);
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.literal("[AI] 실패: " + e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    // ==================================================================
    // /bp ai plan execute (current step)

    /** Execute the current step in multi-step construction. */
    public static int executeCurrentStep(CommandContext<ServerCommandSource> ctx) {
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

        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();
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

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);
        String playerId = player.getUuidAsString();
        var server = source.getServer();

        CompletableFuture.runAsync(() -> {
            try {
                String prompt = AiPromptSupport.buildStepExecutionPrompt(goal, planText, currentStepDesc, stepNum, totalSteps, previousContext, userFeedback, localeCode);
                AiResponse res = r.getService().chat(cfg, List.of(), prompt, context);
                List<String> commands = res.commands();

                if (commands.isEmpty()) {
                    server.execute(() -> source.sendError(Text.literal("[AI] 이 단계에 대한 명령어를 생성하지 못했습니다.")));
                    return;
                }

                server.execute(() -> {
                    player.sendMessage(Text.literal("§a[AI] ✓ " + commands.size() + "개 명령어 생성됨"), false);

                    if (userFeedback != null && !userFeedback.isEmpty()) {
                        PlanState.get(world).clearUserFeedback();
                    }

                    boolean useAuto = stepAuto || cfg.isAutoExecute();
                    if (!useAuto) {
                        player.sendMessage(Text.literal("§7[AI] ─────────────────────"), false);
                        for (String cmd : commands) {
                            player.sendMessage(Text.literal("§7  " + cmd), false);
                        }
                        player.sendMessage(Text.literal("§7[AI] ─────────────────────"), false);
                    }

                    if (useAuto) {
                        AiContextSupport.runCommands(source, commands, playerId);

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
                        r.setPending(playerId, commands);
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

    // ==================================================================
    // /bp ai plan next

    /** Advance to next step. */
    public static int nextStep(CommandContext<ServerCommandSource> ctx) {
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

    // ==================================================================
    // /bp ai plan status

    /** Show multi-step execution status. */
    public static int status(CommandContext<ServerCommandSource> ctx) {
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

        if (current > 1) {
            player.sendMessage(Text.literal("§7[완료한 단계]"), false);
            for (int i = Math.max(0, current - 3); i < current; i++) {
                if (i < allSteps.size()) {
                    player.sendMessage(Text.literal("§7  ✓ " + (i + 1) + ". " + allSteps.get(i)), false);
                }
            }
        }

        if (state.hasNextStep()) {
            player.sendMessage(Text.literal("§a[현재 단계]"), false);
            player.sendMessage(Text.literal("§a  ➜ " + current + ". " + state.getCurrentStepDescription()), false);
        }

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

    // ==================================================================
    // /bp ai plan feedback <message>

    /** Add user feedback during multi-step execution. */
    public static int feedback(CommandContext<ServerCommandSource> ctx, String message) {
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

    // ==================================================================
    // /bp ai plan setauto <true|false>

    /** Set auto-execute mode for multi-step construction. */
    public static int setAuto(CommandContext<ServerCommandSource> ctx, String enabled) {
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

    // ==================================================================
    // 제안에서 직접 실행 (AiAgentHandler.select에서 호출)

    /** 프롬프트에서 목표 추출 (단계 정보 제거). */
    public static String extractGoalFromPrompt(String prompt) {
        String cleaned = prompt.replace("[대규모 계획]", "").trim();

        cleaned = cleaned.replaceAll(",\\s*\\d+-\\d+\\s*단계\\s*계획", "");
        cleaned = cleaned.replaceAll(",\\s*\\d+-\\d+\\s*step\\s*plan", "");

        if (cleaned.contains(" - ")) {
            String[] parts = cleaned.split(" - ");
            if (parts.length > 0) {
                return parts[0].trim();
            }
        }

        return cleaned.trim();
    }

    /** 대규모 계획 직접 실행 (선택된 제안으로부터). {@link #large}와 거의 동일하지만 force 분기 없음. */
    public static int executeLargeDirectly(CommandContext<ServerCommandSource> ctx, String goal) {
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

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);

        source.sendFeedback(() -> Text.literal("[AI] 🏗️ 대규모 건축 계획 수립 중... (이 작업은 시간이 걸릴 수 있습니다)"), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                String prompt = AiPromptSupport.buildPlanLargePrompt(goal, localeCode);
                AiResponse res = r.getService().chatConversation(cfg, List.of(), prompt, context, localeCode);
                String planText = AiPromptSupport.normalizePlanText(res.rawMessage());

                List<String> steps = parsePlanIntoSteps(planText);

                server.execute(() -> {
                    PlanState current = PlanState.get(world);
                    current.startPlan(goal, planText, player);
                    current.initializeMultiStep(steps, player);
                    sendLargePlanIntro(player, goal, steps);
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.literal("[AI] 실패: " + e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    // ==================================================================
    // helpers

    /** Parse plan text into individual steps. */
    static List<String> parsePlanIntoSteps(String planText) {
        List<String> steps = new ArrayList<>();
        if (planText == null || planText.isBlank()) {
            return steps;
        }

        String[] lines = planText.split("\\r?\\n");
        StringBuilder currentStep = new StringBuilder();

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;

            if (trimmed.matches("^(PHASE|단계|Step)\\s*\\d+.*") ||
                trimmed.matches("^\\d+[\\.\\)].*")) {

                if (currentStep.length() > 0) {
                    steps.add(currentStep.toString().trim());
                    currentStep = new StringBuilder();
                }

                currentStep.append(trimmed.replaceFirst("^(PHASE|단계|Step)\\s*\\d+[:\\-\\.]?\\s*", ""));
            } else if (trimmed.startsWith("MATERIALS") || trimmed.startsWith("재료")) {
                break;
            } else if (currentStep.length() > 0 && trimmed.startsWith("-")) {
                currentStep.append(" ").append(trimmed.substring(1).trim());
            }
        }

        if (currentStep.length() > 0) {
            steps.add(currentStep.toString().trim());
        }

        return steps;
    }

    /** 일반(소형) 플랜 시작용 짧은 프롬프트. 대형 플랜은 {@link AiPromptSupport#buildPlanLargePrompt}. */
    static String buildPlanStartPrompt(String goal, String localeCode) {
        String language = localeCode != null && localeCode.toLowerCase().startsWith("ko") ? "Korean" : "English";
        return "Create a detailed Minecraft build plan for the goal below. "
                + "Return a numbered list of 10-100 steps depending on complexity. "
                + "For simple structures use 10-30 steps, for complex structures use 30-100 steps. "
                + "End with a short materials list. "
                + "Output plain text only and respond in " + language + ".\n"
                + "Goal: " + goal;
    }

    static void sendPlanSummary(ServerCommandSource source, PlanState state, String header) {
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

    /** {@link #large}와 {@link #executeLargeDirectly} 가 공유하는 인트로 메시지. */
    private static void sendLargePlanIntro(ServerPlayerEntity player, String goal, List<String> steps) {
        player.sendMessage(Text.literal("§6[AI] ═══════════════════════════════════════"), false);
        player.sendMessage(Text.literal("§6[AI] 🏗️ 대규모 건축 계획 생성 완료!"), false);
        player.sendMessage(Text.literal("§6[AI] ═══════════════════════════════════════"), false);
        player.sendMessage(Text.literal("§e[AI] 목표: §f" + goal), false);
        player.sendMessage(Text.literal("§e[AI] 총 단계: §f" + steps.size() + "개"), false);
        player.sendMessage(Text.literal(""), false);

        for (int i = 0; i < Math.min(steps.size(), 3); i++) {
            String s = steps.get(i);
            player.sendMessage(Text.literal("§a[단계 " + (i + 1) + "] §f" +
                (s.length() > 60 ? s.substring(0, 57) + "..." : s)), false);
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
    }

    private static String noApiKeyMessage(AiConfig cfg, AiRuntime r) {
        return cfg.isUseLocalLlm()
                ? "[AI] 로컬 LLM이 실행 중이 아닙니다. Ollama나 LM Studio를 시작하세요. (설정: " + r.getLoader().getConfigPath() + ")"
                : "[AI] OpenAI API 키가 필요합니다. openAiApiKey를 설정하거나 useLocalLlm을 true로 변경하세요: " + r.getLoader().getConfigPath();
    }
}

