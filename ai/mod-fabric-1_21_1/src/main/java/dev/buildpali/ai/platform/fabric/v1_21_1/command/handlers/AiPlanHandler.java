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
import net.minecraft.text.MutableText;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** /bp ai plan ... 명령군 핸들러 (i18n). */
public final class AiPlanHandler {

    private AiPlanHandler() {}

    private static AiRuntime rt() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    private static MutableText apiMissing(AiConfig cfg, AiRuntime r) {
        return Text.translatable(
                cfg.isUseLocalLlm() ? "ai.common.api_local_missing" : "ai.common.api_openai_missing",
                r.getLoader().getConfigPath().toString());
    }

    // ==================================================================
    // /bp ai plan start [force] <goal>

    public static int start(CommandContext<ServerCommandSource> ctx, String goal, boolean force) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();

        if (!cfg.hasApiKey()) {
            source.sendError(apiMissing(cfg, r));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);
        if (state.isFinal() && !force) {
            source.sendError(Text.translatable("ai.plan.final_locked"));
            return 0;
        }

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);
        source.sendFeedback(() -> Text.translatable("ai.plan.creating"), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                String prompt = buildPlanStartPrompt(goal, localeCode);
                AiResponse res = r.getService().chatConversation(cfg, List.of(), prompt, context, localeCode);
                String planText = AiPromptSupport.normalizePlanText(res.rawMessage());

                server.execute(() -> {
                    PlanState current = PlanState.get(world);
                    current.startPlan(goal, planText, player);
                    sendPlanSummary(source, current, Text.translatable("ai.plan.created"));
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.translatable("ai.common.failed", e.getMessage())));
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
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();

        if (!cfg.hasApiKey()) {
            source.sendError(apiMissing(cfg, r));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);
        if (!state.hasPlan()) {
            source.sendError(Text.translatable("ai.plan.no_plan"));
            return 0;
        }
        if (state.isFinal()) {
            source.sendError(Text.translatable("ai.plan.final_refine_blocked"));
            return 0;
        }

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);
        source.sendFeedback(() -> Text.translatable("ai.plan.refining"), false);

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
                    sendPlanSummary(source, current, Text.translatable("ai.plan.refined"));
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.translatable("ai.common.failed", e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    // ==================================================================
    // /bp ai plan finalize
    public static int finalize_(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);
        if (!state.hasPlan()) {
            source.sendError(Text.translatable("ai.plan.no_plan"));
            return 0;
        }

        state.finalizePlan(player);
        sendPlanSummary(source, state, Text.translatable("ai.plan.finalized"));
        return Command.SINGLE_SUCCESS;
    }

    // ==================================================================
    // /bp ai plan large [force] <goal>

    public static int large(CommandContext<ServerCommandSource> ctx, String goal, boolean force) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }

        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();
        if (!cfg.hasApiKey()) {
            source.sendError(cfg.isUseLocalLlm()
                    ? Text.translatable("ai.plan.large.local_missing", r.getLoader().getConfigPath().toString())
                    : Text.translatable("ai.plan.large.openai_missing"));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);
        if (state.isFinal() && !force) {
            source.sendError(Text.translatable("ai.plan.large.final_locked"));
            return 0;
        }

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);

        source.sendFeedback(() -> Text.translatable("ai.plan.large.creating"), false);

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
                server.execute(() -> source.sendError(Text.translatable("ai.common.failed", e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    // ==================================================================
    // /bp ai plan execute

    public static int executeCurrentStep(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);

        if (!state.isMultiStepMode()) {
            source.sendError(Text.translatable("ai.plan.exec.not_multi"));
            return 0;
        }

        if (!state.hasNextStep()) {
            source.sendFeedback(() -> Text.translatable("ai.plan.exec.all_done"), false);
            return 0;
        }

        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();
        if (!cfg.hasApiKey()) {
            source.sendError(Text.translatable("ai.plan.exec.api_needed"));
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

        source.sendFeedback(() -> Text.translatable("ai.plan.exec.step_running", stepNum, totalSteps), false);
        source.sendFeedback(() -> Text.translatable("ai.plan.exec.step_desc", currentStepDesc), false);

        if (userFeedback != null && !userFeedback.isEmpty()) {
            source.sendFeedback(() -> Text.translatable("ai.plan.exec.user_hint", userFeedback), false);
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
                    server.execute(() -> source.sendError(Text.translatable("ai.plan.exec.no_cmds")));
                    return;
                }

                server.execute(() -> {
                    player.sendMessage(Text.translatable("ai.plan.exec.generated", commands.size()), false);

                    if (userFeedback != null && !userFeedback.isEmpty()) {
                        PlanState.get(world).clearUserFeedback();
                    }

                    boolean useAuto = stepAuto || cfg.isAutoExecute();
                    if (!useAuto) {
                        player.sendMessage(Text.translatable("ai.plan.exec.divider"), false);
                        for (String cmd : commands) {
                            player.sendMessage(Text.translatable("ai.plan.exec.cmd_line", cmd), false);
                        }
                        player.sendMessage(Text.translatable("ai.plan.exec.divider"), false);
                    }

                    if (useAuto) {
                        AiContextSupport.runCommands(source, commands, playerId);

                        String newContext = "Completed step " + stepNum + ": " + currentStepDesc;
                        PlanState.get(world).setStepContext(
                            previousContext.isEmpty() ? newContext : previousContext + "\n" + newContext
                        );

                        player.sendMessage(Text.translatable("ai.plan.exec.step_done", stepNum), false);
                        if (state.hasNextStep()) {
                            player.sendMessage(Text.translatable("ai.plan.exec.next_hint"), false);
                        } else {
                            player.sendMessage(Text.translatable("ai.plan.exec.all_done_short"), false);
                        }
                    } else {
                        r.setPending(playerId, commands);
                        player.sendMessage(Text.translatable("ai.plan.exec.approve_hint"), false);
                        player.sendMessage(Text.translatable("ai.plan.exec.reject_hint"), false);
                    }
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.translatable("ai.common.failed", e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    // ==================================================================
    // /bp ai plan next

    public static int nextStep(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);

        if (!state.isMultiStepMode()) {
            source.sendError(Text.translatable("ai.plan.exec.not_multi"));
            return 0;
        }

        if (!state.hasNextStep()) {
            source.sendFeedback(() -> Text.translatable("ai.plan.next.at_last"), false);
            return 0;
        }

        state.advanceStep(player);

        if (state.hasNextStep()) {
            String nextDesc = state.getCurrentStepDescription();
            int stepNum = state.getCurrentStepNumber();
            int totalSteps = state.getTotalSteps();

            player.sendMessage(Text.translatable("ai.plan.next.divider"), false);
            player.sendMessage(Text.translatable("ai.plan.next.advance", stepNum, totalSteps), false);
            player.sendMessage(Text.translatable("ai.plan.next.desc", nextDesc), false);
            player.sendMessage(Text.translatable("ai.plan.next.exec_hint"), false);
            player.sendMessage(Text.translatable("ai.plan.next.divider"), false);
        } else {
            player.sendMessage(Text.translatable("ai.plan.next.all_done"), false);
            state.resetMultiStep();
        }

        return Command.SINGLE_SUCCESS;
    }

    // ==================================================================
    // /bp ai plan status

    public static int status(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);

        if (!state.isMultiStepMode()) {
            source.sendFeedback(() -> Text.translatable("ai.plan.status.not_multi"), false);
            if (state.hasPlan()) {
                sendPlanSummary(source, state, Text.translatable("ai.plan.current"));
            }
            return Command.SINGLE_SUCCESS;
        }

        int current = state.getCurrentStepNumber();
        int total = state.getTotalSteps();
        List<String> allSteps = state.getAllSteps();

        player.sendMessage(Text.translatable("ai.plan.next.divider"), false);
        player.sendMessage(Text.translatable("ai.plan.status.header"), false);
        player.sendMessage(Text.translatable("ai.plan.next.divider"), false);
        player.sendMessage(Text.translatable("ai.plan.status.goal", state.getGoal()), false);
        player.sendMessage(Text.translatable("ai.plan.status.progress", current, total), false);
        player.sendMessage(Text.literal(""), false);

        if (current > 1) {
            player.sendMessage(Text.translatable("ai.plan.status.completed"), false);
            for (int i = Math.max(0, current - 3); i < current; i++) {
                if (i < allSteps.size()) {
                    player.sendMessage(Text.translatable("ai.plan.status.completed_entry", (i + 1), allSteps.get(i)), false);
                }
            }
        }

        if (state.hasNextStep()) {
            player.sendMessage(Text.translatable("ai.plan.status.current"), false);
            player.sendMessage(Text.translatable("ai.plan.status.current_entry", current, state.getCurrentStepDescription()), false);
        }

        if (current < total) {
            player.sendMessage(Text.translatable("ai.plan.status.next"), false);
            for (int i = current; i < Math.min(current + 2, total); i++) {
                if (i < allSteps.size()) {
                    player.sendMessage(Text.translatable("ai.plan.status.next_entry", (i + 1), allSteps.get(i)), false);
                }
            }
        }

        player.sendMessage(Text.literal(""), false);
        if (state.hasNextStep()) {
            player.sendMessage(Text.translatable("ai.plan.next.exec_hint"), false);
        } else {
            player.sendMessage(Text.translatable("ai.plan.status.done"), false);
        }
        player.sendMessage(Text.translatable("ai.plan.next.divider"), false);

        return Command.SINGLE_SUCCESS;
    }

    // ==================================================================
    // /bp ai plan feedback

    public static int feedback(CommandContext<ServerCommandSource> ctx, String message) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);

        if (!state.isMultiStepMode()) {
            source.sendError(Text.translatable("ai.plan.feedback.not_multi"));
            return 0;
        }

        state.setUserFeedback(message);
        player.sendMessage(Text.translatable("ai.plan.feedback.saved"), false);
        player.sendMessage(Text.translatable("ai.plan.feedback.content", message), false);
        player.sendMessage(Text.translatable("ai.plan.feedback.applied"), false);

        return Command.SINGLE_SUCCESS;
    }

    // ==================================================================
    // /bp ai plan setauto

    public static int setAuto(CommandContext<ServerCommandSource> ctx, String enabled) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);

        if (!state.isMultiStepMode()) {
            source.sendError(Text.translatable("ai.plan.setauto.not_multi"));
            return 0;
        }

        boolean auto = "true".equalsIgnoreCase(enabled);
        state.setStepAutoExecute(auto);

        player.sendMessage(Text.translatable("ai.plan.setauto.set",
                Text.translatable(auto ? "ai.plan.setauto.on" : "ai.plan.setauto.off")), false);
        player.sendMessage(Text.translatable(auto ? "ai.plan.setauto.on_hint" : "ai.plan.setauto.off_hint"), false);

        return Command.SINGLE_SUCCESS;
    }

    // ==================================================================
    // 제안에서 직접 실행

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

    public static int executeLargeDirectly(CommandContext<ServerCommandSource> ctx, String goal) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }

        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();

        if (!cfg.hasApiKey()) {
            source.sendError(cfg.isUseLocalLlm()
                    ? Text.translatable("ai.common.api_local_missing", r.getLoader().getConfigPath().toString())
                    : Text.translatable("ai.common.api_openai_missing", r.getLoader().getConfigPath().toString()));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);
        if (state.isFinal()) {
            source.sendError(Text.translatable("ai.plan.large.final_locked"));
            return 0;
        }

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);

        source.sendFeedback(() -> Text.translatable("ai.plan.large.creating"), false);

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
                server.execute(() -> source.sendError(Text.translatable("ai.common.failed", e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    // ==================================================================
    // helpers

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

    static String buildPlanStartPrompt(String goal, String localeCode) {
        String language = localeCode != null && localeCode.toLowerCase().startsWith("ko") ? "Korean" : "English";
        return "Create a detailed Minecraft build plan for the goal below. "
                + "Return a numbered list of 10-100 steps depending on complexity. "
                + "For simple structures use 10-30 steps, for complex structures use 30-100 steps. "
                + "End with a short materials list. "
                + "Output plain text only and respond in " + language + ".\n"
                + "Goal: " + goal;
    }

    static void sendPlanSummary(ServerCommandSource source, PlanState state, net.minecraft.text.Text header) {
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            return;
        }
        player.sendMessage(Text.translatable("ai.plan.summary.header", header), false);
        player.sendMessage(Text.translatable("ai.plan.summary.goal", state.getGoal()), false);
        player.sendMessage(Text.translatable("ai.plan.summary.status",
                state.getStatus(), state.getRevision(), state.getLastEditedByName()), false);
        String planText = state.getPlanText();
        if (planText == null || planText.isBlank()) {
            player.sendMessage(Text.translatable("ai.plan.summary.empty"), false);
            return;
        }
        for (String line : planText.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            player.sendMessage(Text.translatable("ai.plan.summary.line", trimmed), false);
        }
    }

    private static void sendLargePlanIntro(ServerPlayerEntity player, String goal, List<String> steps) {
        player.sendMessage(Text.translatable("ai.plan.next.divider"), false);
        player.sendMessage(Text.translatable("ai.plan.large.intro.header"), false);
        player.sendMessage(Text.translatable("ai.plan.next.divider"), false);
        player.sendMessage(Text.translatable("ai.plan.large.intro.goal", goal), false);
        player.sendMessage(Text.translatable("ai.plan.large.intro.total", steps.size()), false);
        player.sendMessage(Text.literal(""), false);

        for (int i = 0; i < Math.min(steps.size(), 3); i++) {
            String s = steps.get(i);
            String shortened = s.length() > 60 ? s.substring(0, 57) + "..." : s;
            player.sendMessage(Text.translatable("ai.plan.large.intro.step", (i + 1), shortened), false);
        }
        if (steps.size() > 3) {
            player.sendMessage(Text.translatable("ai.plan.large.intro.more", steps.size() - 3), false);
        }

        player.sendMessage(Text.literal(""), false);
        player.sendMessage(Text.translatable("ai.plan.large.intro.next_cmds"), false);
        player.sendMessage(Text.translatable("ai.plan.large.intro.cmd_exec"), false);
        player.sendMessage(Text.translatable("ai.plan.large.intro.cmd_next"), false);
        player.sendMessage(Text.translatable("ai.plan.large.intro.cmd_status"), false);
        player.sendMessage(Text.translatable("ai.plan.next.divider"), false);
    }
}

