package dev.buildpali.ai.platform.fabric.v1_21_1.command;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiAgentHandler;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiAnalysisHandler;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiConfigHandler;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiHistoryHandler;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiMcpHandler;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiPlanHandler;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiStatusHandler;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiStrategyHandler;


import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiConfig;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.network.AiChatEventBridge;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.LocalModelCache;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.CloudModelCache;
import dev.buildpali.api.platform.PermissionUtil;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.List;

/**
 * /bp ai commands (chat + agent) with auto execution and history.
 */
public final class AiCommands {
    private AiCommands() {
    }

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        // Keep LocalModelCache TTL synchronized with runtime config.
        LocalModelCache.ttlSecondsSupplier = () -> getRuntime().getConfig().getLocalModelsCacheTtlSeconds();

        LiteralArgumentBuilder<ServerCommandSource> ai = CommandManager.literal("ai")
                .requires(source -> PermissionUtil.hasPermission(source, "buildpali.ai", 2))
                .executes(ctx -> {
                    try {
                        Class<?> helpCommands = Class.forName(
                                "dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands");
                        Object result = helpCommands
                                .getMethod("showCategoryPage", ServerCommandSource.class, String.class)
                                .invoke(null, ctx.getSource(), "ai");
                        if (result instanceof Integer) {
                            return (Integer) result;
                        }
                        return Command.SINGLE_SUCCESS;
                    } catch (Throwable ignored) {
                        ctx.getSource().sendFeedback(() -> Text.translatable("ai.cmd.root_usage"), false);
                        return Command.SINGLE_SUCCESS;
                    }
                });

        ai.then(CommandManager.literal("status")
                .executes(AiStatusHandler::executeStatus));

        ai.then(CommandManager.literal("scan")
                .executes(AiAgentHandler::scan));

        ai.then(CommandManager.literal("objectify")
                .executes(AiAgentHandler::objectify));

        ai.then(CommandManager.literal("object")
                .then(CommandManager.literal("add")
                        .then(CommandManager.argument("name", StringArgumentType.greedyString())
                                .executes(ctx -> AiAgentHandler.objectAdd(ctx, StringArgumentType.getString(ctx, "name")))))
                .then(CommandManager.literal("remove")
                        .then(CommandManager.argument("name", StringArgumentType.greedyString())
                                .executes(ctx -> AiAgentHandler.objectRemove(ctx, StringArgumentType.getString(ctx, "name")))))
                .then(CommandManager.literal("list")
                        .executes(AiAgentHandler::objectList)));

        ai.then(CommandManager.literal("reload")
                .executes(ctx -> {
                    getRuntime().reload();
                    ctx.getSource().sendFeedback(() -> Text.translatable("ai.cmd.reloaded"), false);
                    return Command.SINGLE_SUCCESS;
                }));

        ai.then(CommandManager.literal("reset")
                .executes(ctx -> {
                    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                    getRuntime().resetSession(player.getUuidAsString());
                    ctx.getSource().sendFeedback(() -> Text.translatable("ai.cmd.cleared"), false);
                    return Command.SINGLE_SUCCESS;
                }));

        ai.then(CommandManager.literal("approve")
                .executes(AiAgentHandler::approve));

        ai.then(CommandManager.literal("reject")
                .executes(ctx -> {
                    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                    String playerId = player.getUuidAsString();
                    AiRuntime runtime = getRuntime();
                    String turnId = runtime.consumePendingTurnId(playerId);
                    runtime.setPending(playerId, List.of());
                    String discarded = Text.translatable("ai.cmd.pending_discarded").getString();
                    boolean sentStructured = AiChatEventBridge.sendDone(player, turnId, 0, 0, discarded);
                    if (!sentStructured) {
                        ctx.getSource().sendFeedback(() -> Text.translatable("ai.cmd.pending_discarded"), false);
                    }
                    return Command.SINGLE_SUCCESS;
                }));


        ai.then(CommandManager.literal("agent")
                .then(CommandManager.argument("prompt", StringArgumentType.greedyString())
                        .executes(ctx -> AiAgentHandler.agent(ctx, StringArgumentType.getString(ctx, "prompt")))));

        ai.then(CommandManager.literal("orchestrate")
                .then(CommandManager.argument("prompt", StringArgumentType.greedyString())
                        .executes(ctx -> AiAgentHandler.orchestrate(ctx, StringArgumentType.getString(ctx, "prompt")))));

        ai.then(CommandManager.literal("chat")
                .then(CommandManager.argument("message", StringArgumentType.greedyString())
                        .executes(ctx -> AiAgentHandler.chat(ctx, StringArgumentType.getString(ctx, "message")))));

        ai.then(CommandManager.literal("history")
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(() -> Text.translatable("ai.cmd.history_usage"), false);
                    return Command.SINGLE_SUCCESS;
                })
                .then(CommandManager.literal("undo")
                        .executes(AiHistoryHandler::undo)
                        .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 50))
                                .executes(ctx -> AiHistoryHandler.undoMultiple(ctx, IntegerArgumentType.getInteger(ctx, "count")))))
                .then(CommandManager.literal("rollback")
                        .executes(AiHistoryHandler::rollback)
                        .then(CommandManager.argument("tag", StringArgumentType.greedyString())
                                .executes(ctx -> AiHistoryHandler.rollbackWithTag(ctx, StringArgumentType.getString(ctx, "tag")))))
                .then(CommandManager.literal("redo")
                        .executes(AiHistoryHandler::redo)
                        .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 50))
                                .executes(ctx -> AiHistoryHandler.redoMultiple(ctx, IntegerArgumentType.getInteger(ctx, "count")))))
                .then(CommandManager.literal("list")
                        .executes(AiHistoryHandler::list))
                .then(CommandManager.literal("clear")
                        .executes(AiHistoryHandler::clear)));

        // Tree analysis command
        ai.then(CommandManager.literal("analyzeTree")
                .executes(AiAnalysisHandler::executeAnalyzeTree));

        // Build evaluation audit command
        ai.then(CommandManager.literal("evaluate")
                .executes(AiAnalysisHandler::executeEvaluate)
                .then(CommandManager.argument("scores", StringArgumentType.greedyString())
                        .executes(ctx -> AiAnalysisHandler.executeEvaluateWithArgs(ctx, StringArgumentType.getString(ctx, "scores")))));

        // Color variance command
        ai.then(CommandManager.literal("colorvariance")
                .executes(AiAnalysisHandler::executeColorVariance));


        // Config command
        ai.then(CommandManager.literal("config")
                .executes(AiConfigHandler::help)
                .then(CommandManager.literal("useLocal")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> AiConfigHandler.setUseLocal(ctx, StringArgumentType.getString(ctx, "enabled")))))
                .then(CommandManager.literal("model")
                        .then(CommandManager.argument("model", StringArgumentType.word())
                                .suggests((ctx, builder) -> CloudModelCache.suggestCloudModels(
                                        builder,
                                        getRuntime().getConfig().getOpenAiApiKey(),
                                        getRuntime().getConfig().getBaseUrl()))
                                .executes(ctx -> AiConfigHandler.setModel(ctx, StringArgumentType.getString(ctx, "model")))))
                .then(CommandManager.literal("localModel")
                        .then(CommandManager.argument("model", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> LocalModelCache.suggestLocalModels(builder))
                                .executes(ctx -> AiConfigHandler.setLocalModel(ctx, StringArgumentType.getString(ctx, "model")))))
                .then(CommandManager.literal("apiKey")
                        .then(CommandManager.argument("key", StringArgumentType.greedyString())
                                .executes(ctx -> AiConfigHandler.setApiKey(ctx, StringArgumentType.getString(ctx, "key")))))
                .then(CommandManager.literal("temperature")
                        .then(CommandManager.argument("temp", StringArgumentType.word())
                                .executes(ctx -> AiConfigHandler.setTemperature(ctx, StringArgumentType.getString(ctx, "temp")))))
                .then(CommandManager.literal("autoExecute")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> AiConfigHandler.setAutoExecute(ctx, StringArgumentType.getString(ctx, "enabled")))))
                .then(CommandManager.literal("chainOfThought")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> AiConfigHandler.setChainOfThought(ctx, StringArgumentType.getString(ctx, "enabled")))))
                .then(CommandManager.literal("fewShot")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> AiConfigHandler.setFewShot(ctx, StringArgumentType.getString(ctx, "enabled")))))
                .then(CommandManager.literal("maxTokens")
                        .then(CommandManager.argument("tokens", StringArgumentType.word())
                                .executes(ctx -> AiConfigHandler.setMaxTokens(ctx, StringArgumentType.getString(ctx, "tokens")))))
                .then(CommandManager.literal("localCacheTtl")
                        .then(CommandManager.argument("seconds", StringArgumentType.word())
                                .executes(ctx -> AiConfigHandler.setLocalCacheTtl(ctx, StringArgumentType.getString(ctx, "seconds"))))));

        ai.then(CommandManager.literal("plan")
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(() -> Text.translatable("ai.cmd.plan_usage"), false);
                    return Command.SINGLE_SUCCESS;
                })
                .then(CommandManager.literal("start")
                        .then(CommandManager.literal("force")
                                .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                        .executes(ctx -> AiPlanHandler.start(ctx, StringArgumentType.getString(ctx, "goal"), true))))
                        .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                .executes(ctx -> AiPlanHandler.start(ctx, StringArgumentType.getString(ctx, "goal"), false))))
                .then(CommandManager.literal("refine")
                        .then(CommandManager.argument("note", StringArgumentType.greedyString())
                                .executes(ctx -> AiPlanHandler.refine(ctx, StringArgumentType.getString(ctx, "note")))))
                .then(CommandManager.literal("finalize")
                        .executes(AiPlanHandler::finalize_))
                .then(CommandManager.literal("large")
                        .then(CommandManager.literal("force")
                                .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                        .executes(ctx -> AiPlanHandler.large(ctx, StringArgumentType.getString(ctx, "goal"), true))))
                        .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                .executes(ctx -> AiPlanHandler.large(ctx, StringArgumentType.getString(ctx, "goal"), false))))
                .then(CommandManager.literal("execute")
                        .executes(AiPlanHandler::executeCurrentStep))
                .then(CommandManager.literal("next")
                        .executes(AiPlanHandler::nextStep))
                .then(CommandManager.literal("status")
                        .executes(AiPlanHandler::status))
                .then(CommandManager.literal("feedback")
                        .then(CommandManager.argument("message", StringArgumentType.greedyString())
                                .executes(ctx -> AiPlanHandler.feedback(ctx, StringArgumentType.getString(ctx, "message")))))
                .then(CommandManager.literal("auto")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> AiPlanHandler.setAuto(ctx, StringArgumentType.getString(ctx, "enabled"))))));

        // Phase 10: Strategy performance monitoring
        ai.then(CommandManager.literal("strategy")
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(() -> Text.translatable("ai.cmd.strategy_usage"), false);
                    return Command.SINGLE_SUCCESS;
                })
                .then(CommandManager.literal("status")
                        .executes(AiStrategyHandler::executeStrategyStatus))
                .then(CommandManager.literal("weights")
                        .executes(AiStrategyHandler::executeStrategyWeights))
                .then(CommandManager.literal("preset")
                        .then(CommandManager.argument("name", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("conservative");
                                    builder.suggest("balanced");
                                    builder.suggest("aggressive");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> AiStrategyHandler.executeStrategyPreset(
                                        ctx,
                                        StringArgumentType.getString(ctx, "name")))))
                .then(CommandManager.literal("compare")
                        .executes(AiStrategyHandler::executeStrategyCompare))
                .then(CommandManager.literal("circuit")
                        .executes(AiStrategyHandler::executeStrategyCircuit)
                        .then(CommandManager.literal("reset")
                                .executes(AiStrategyHandler::executeStrategyCircuitReset)))
                .then(CommandManager.literal("reset")
                        .executes(AiStrategyHandler::executeStrategyReset)));

        // module, pipeline and prompts: their handlers existed but were never attached ("unknown command")
        ModuleCommands.attach(ai);
        AiMcpHandler.attach(ai);

        CommandNode<ServerCommandSource> bpNode = dispatcher.getRoot().getChild("bp");
        if (bpNode != null) {
            bpNode.addChild(ai.build());
        } else {
            dispatcher.register(CommandManager.literal("bp").then(ai));
        }
    }

    // ...existing code...

    private static AiRuntime getRuntime() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    public static void sendJoinGuide(ServerCommandSource src) {
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();

        src.sendFeedback(() -> Text.translatable("ai.cmd.guide"), false);
        src.sendFeedback(() -> Text.translatable("ai.cmd.config_guide"), false);

        if (cfg.isUseLocalLlm()) {
            AiConfigHandler.listLocalModelsAsync(src, true);
        } else if (!cfg.hasApiKey()) {
            src.sendFeedback(() -> Text.translatable("ai.cmd.apikey_missing_guide"), false);
        }
    }


    // ...existing code...
    // Tree analysis moved to AiAnalysisHandler

    /**
     * Selection 정보를 포맷팅된 문자열로 반환 (공개 유틸리티, AiAnalysisHandler로 위임)
     * 예: "cuboid 20x15x8 (2400 blocks) filled(65%) stone(45%) oak_log(30%)"
     */
    public static String getSelectionInfo(ServerPlayerEntity player) {
        return AiAnalysisHandler.getSelectionInfo(player);
    }

    // ...existing code...
    // Strategy performance monitoring moved to AiStrategyHandler (Phase 10)
}
