package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiErrorText;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;

import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiConfig;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiResponse;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.PlanState;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.plan.AiPlanMultiStepHandler;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.plan.AiPlanPresentationHelper;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiContextSupport;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiPromptSupport;

import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * /bp ai plan ... command handler.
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
            source.sendError(LocalizationService.translated("ai.common.players_only"));
            return 0;
        }
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();

        if (!cfg.hasApiKey()) {
            source.sendError(AiPlanPresentationHelper.apiMissing(cfg, r));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);
        if (state.isFinal() && !force) {
            source.sendError(LocalizationService.translated("ai.plan.final_locked"));
            return 0;
        }

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);
        source.sendFeedback(() -> LocalizationService.translated("ai.plan.creating"), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                String prompt = AiPlanPresentationHelper.buildPlanStartPrompt(goal, localeCode);
                AiResponse res = r.getService().chatConversation(cfg, List.of(), prompt, context, localeCode);
                String planText = AiPromptSupport.normalizePlanText(res.rawMessage());

                server.execute(() -> {
                    PlanState current = PlanState.get(world);
                    current.startPlan(goal, planText, player);
                    AiPlanPresentationHelper.sendPlanSummary(source, current, LocalizationService.translated("ai.plan.created"));
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(LocalizationService.translated("ai.common.failed", AiErrorText.of(e))));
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
            source.sendError(LocalizationService.translated("ai.common.players_only"));
            return 0;
        }
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();

        if (!cfg.hasApiKey()) {
            source.sendError(AiPlanPresentationHelper.apiMissing(cfg, r));
            return 0;
        }

        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);
        if (!state.hasPlan()) {
            source.sendError(LocalizationService.translated("ai.plan.no_plan"));
            return 0;
        }
        if (state.isFinal()) {
            source.sendError(LocalizationService.translated("ai.plan.final_refine_blocked"));
            return 0;
        }

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);
        source.sendFeedback(() -> LocalizationService.translated("ai.plan.refining"), false);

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
                    AiPlanPresentationHelper.sendPlanSummary(source, current, LocalizationService.translated("ai.plan.refined"));
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(LocalizationService.translated("ai.common.failed", AiErrorText.of(e))));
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
            source.sendError(LocalizationService.translated("ai.common.players_only"));
            return 0;
        }
        ServerWorld world = source.getWorld();
        PlanState state = PlanState.get(world);
        if (!state.hasPlan()) {
            source.sendError(LocalizationService.translated("ai.plan.no_plan"));
            return 0;
        }

        state.finalizePlan(player);
        AiPlanPresentationHelper.sendPlanSummary(source, state, LocalizationService.translated("ai.plan.finalized"));
        return Command.SINGLE_SUCCESS;
    }

    // ==================================================================
    // Multi-Step Delegations

    public static int large(CommandContext<ServerCommandSource> ctx, String goal, boolean force) {
        return AiPlanMultiStepHandler.large(ctx, goal, force);
    }

    public static int executeCurrentStep(CommandContext<ServerCommandSource> ctx) {
        return AiPlanMultiStepHandler.executeCurrentStep(ctx);
    }

    public static int nextStep(CommandContext<ServerCommandSource> ctx) {
        return AiPlanMultiStepHandler.nextStep(ctx);
    }

    public static int status(CommandContext<ServerCommandSource> ctx) {
        return AiPlanMultiStepHandler.status(ctx);
    }

    public static int feedback(CommandContext<ServerCommandSource> ctx, String message) {
        return AiPlanMultiStepHandler.feedback(ctx, message);
    }

    public static int setAuto(CommandContext<ServerCommandSource> ctx, String enabled) {
        return AiPlanMultiStepHandler.setAuto(ctx, enabled);
    }

    public static String extractGoalFromPrompt(String prompt) {
        return AiPlanPresentationHelper.extractGoalFromPrompt(prompt);
    }

    public static int executeLargeDirectly(CommandContext<ServerCommandSource> ctx, String goal) {
        return AiPlanMultiStepHandler.executeLargeDirectly(ctx, goal);
    }
}