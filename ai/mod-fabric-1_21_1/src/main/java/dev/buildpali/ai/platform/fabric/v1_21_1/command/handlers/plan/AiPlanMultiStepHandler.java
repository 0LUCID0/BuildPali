package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.plan;

import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiErrorText;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiConfig;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiResponse;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.PlanState;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiConfigHandler;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiContextSupport;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiPromptSupport;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Handles multi-step plan generation, execution, advancing, feedback, and status inspection.
 */
public final class AiPlanMultiStepHandler {
    private AiPlanMultiStepHandler() {}

    private static AiRuntime rt() {
        return BuildPaliAiFabricMod.getRuntime();
    }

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

                List<String> steps = AiPlanPresentationHelper.parsePlanIntoSteps(planText);

                server.execute(() -> {
                    PlanState current = PlanState.get(world);
                    current.startPlan(goal, planText, player);
                    current.initializeMultiStep(steps, player);
                    AiPlanPresentationHelper.sendLargePlanIntro(player, goal, steps);
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.translatable("ai.common.failed", AiErrorText.of(e))));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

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
                server.execute(() -> source.sendError(Text.translatable("ai.common.failed", AiErrorText.of(e))));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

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
            player.sendMessage(Text.translatable("ai.plan.exec.step_desc", nextDesc), false);
            player.sendMessage(Text.translatable("ai.plan.next.exec_hint"), false);
            player.sendMessage(Text.translatable("ai.plan.next.divider"), false);
        } else {
            player.sendMessage(Text.translatable("ai.plan.next.all_done"), false);
            state.resetMultiStep();
        }

        return Command.SINGLE_SUCCESS;
    }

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
                AiPlanPresentationHelper.sendPlanSummary(source, state, Text.translatable("ai.plan.current"));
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
            source.sendError(Text.translatable("ai.plan.exec.not_multi"));
            return 0;
        }

        state.setUserFeedback(message);
        player.sendMessage(Text.translatable("ai.plan.feedback.saved"), false);
        player.sendMessage(Text.translatable("ai.plan.feedback.content", message), false);
        player.sendMessage(Text.translatable("ai.plan.feedback.applied"), false);

        return Command.SINGLE_SUCCESS;
    }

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
            source.sendError(Text.translatable("ai.plan.exec.not_multi"));
            return 0;
        }

        Boolean parsed = AiConfigHandler.parseToggle(enabled);
        if (parsed == null) {
            source.sendError(Text.translatable("ai.config.toggle.invalid", enabled));
            return 0;
        }
        boolean auto = parsed;
        state.setStepAutoExecute(auto);

        player.sendMessage(Text.translatable("ai.plan.setauto.set",
                Text.translatable(auto ? "ai.plan.setauto.on" : "ai.plan.setauto.off")), false);
        player.sendMessage(Text.translatable(auto ? "ai.plan.setauto.on_hint" : "ai.plan.setauto.off_hint"), false);

        return Command.SINGLE_SUCCESS;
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

                List<String> steps = AiPlanPresentationHelper.parsePlanIntoSteps(planText);

                server.execute(() -> {
                    PlanState current = PlanState.get(world);
                    current.startPlan(goal, planText, player);
                    current.initializeMultiStep(steps, player);
                    AiPlanPresentationHelper.sendLargePlanIntro(player, goal, steps);
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.translatable("ai.common.failed", AiErrorText.of(e))));
            }
        });

        return Command.SINGLE_SUCCESS;
    }
}