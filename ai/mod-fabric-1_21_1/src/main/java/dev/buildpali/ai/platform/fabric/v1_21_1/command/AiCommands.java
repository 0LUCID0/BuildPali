package dev.buildpali.ai.platform.fabric.v1_21_1.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiConfig;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.LocalModelCache;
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
                    ctx.getSource().sendFeedback(() -> Text.literal("[AI] /bp ai <chat|agent|approve|reject|history|reset|status|reload|config|plan>"), false);
                    return Command.SINGLE_SUCCESS;
                });

        ai.then(CommandManager.literal("status")
                .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiStatusHandler::executeStatus));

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
                .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiAgentHandler::approve));

        ai.then(CommandManager.literal("reject")
                .executes(ctx -> {
                    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                    getRuntime().setPending(player.getUuidAsString(), List.of());
                    ctx.getSource().sendFeedback(() -> Text.literal("[AI] Pending commands discarded."), false);
                    return Command.SINGLE_SUCCESS;
                }));


        ai.then(CommandManager.literal("agent")
                .then(CommandManager.argument("prompt", StringArgumentType.greedyString())
                        .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiAgentHandler.agent(ctx, StringArgumentType.getString(ctx, "prompt")))));

        ai.then(CommandManager.literal("chat")
                .then(CommandManager.argument("message", StringArgumentType.greedyString())
                        .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiAgentHandler.chat(ctx, StringArgumentType.getString(ctx, "message")))));

        ai.then(CommandManager.literal("history")
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(() -> Text.literal("[AI] /bp ai history <undo|redo|list|clear> [횟수]"), false);
                    return Command.SINGLE_SUCCESS;
                })
                .then(CommandManager.literal("undo")
                        .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiHistoryHandler::undo)
                        .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 50))
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiHistoryHandler.undoMultiple(ctx, IntegerArgumentType.getInteger(ctx, "count")))))
                .then(CommandManager.literal("redo")
                        .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiHistoryHandler::redo)
                        .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 50))
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiHistoryHandler.redoMultiple(ctx, IntegerArgumentType.getInteger(ctx, "count")))))
                .then(CommandManager.literal("list")
                        .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiHistoryHandler.list(ctx, 10)))
                .then(CommandManager.literal("clear")
                        .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiHistoryHandler::clear)));

        // Tree analysis command
        ai.then(CommandManager.literal("analyzeTree")
                .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiAnalysisHandler::executeAnalyzeTree));

        // Build evaluation audit command
        ai.then(CommandManager.literal("evaluate")
                .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiAnalysisHandler::executeEvaluate)
                .then(CommandManager.argument("scores", StringArgumentType.greedyString())
                        .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiAnalysisHandler.executeEvaluateWithArgs(ctx, StringArgumentType.getString(ctx, "scores")))));

        // Color variance command
        ai.then(CommandManager.literal("colorvariance")
                .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiAnalysisHandler::executeColorVariance));


        // Config command
        ai.then(CommandManager.literal("config")
                .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiConfigHandler::help)
                .then(CommandManager.literal("useLocal")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiConfigHandler.setUseLocal(ctx, StringArgumentType.getString(ctx, "enabled")))))
                .then(CommandManager.literal("model")
                        .then(CommandManager.argument("name", StringArgumentType.greedyString())
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiConfigHandler.setModel(ctx, StringArgumentType.getString(ctx, "name")))))
                .then(CommandManager.literal("localModel")
                        .then(CommandManager.argument("name", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> LocalModelCache.suggestLocalModels(builder))
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiConfigHandler.setLocalModel(ctx, StringArgumentType.getString(ctx, "name")))))
                .then(CommandManager.literal("apiKey")
                        .then(CommandManager.argument("key", StringArgumentType.greedyString())
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiConfigHandler.setApiKey(ctx, StringArgumentType.getString(ctx, "key")))))
                .then(CommandManager.literal("temperature")
                        .then(CommandManager.argument("value", StringArgumentType.word())
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiConfigHandler.setTemperature(ctx, StringArgumentType.getString(ctx, "value")))))
                .then(CommandManager.literal("autoExecute")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiConfigHandler.setAutoExecute(ctx, StringArgumentType.getString(ctx, "enabled")))))
                .then(CommandManager.literal("chainOfThought")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiConfigHandler.setChainOfThought(ctx, StringArgumentType.getString(ctx, "enabled")))))
                .then(CommandManager.literal("fewShot")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiConfigHandler.setFewShot(ctx, StringArgumentType.getString(ctx, "enabled")))))
                .then(CommandManager.literal("maxTokens")
                        .then(CommandManager.argument("value", StringArgumentType.word())
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiConfigHandler.setMaxTokens(ctx, StringArgumentType.getString(ctx, "value")))))
                .then(CommandManager.literal("localCacheTtl")
                        .then(CommandManager.argument("seconds", StringArgumentType.word())
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiConfigHandler.setLocalCacheTtl(ctx, StringArgumentType.getString(ctx, "seconds"))))));

        ai.then(CommandManager.literal("plan")
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(() -> Text.literal("[AI] /bp ai plan <start|refine|finalize|execute|next|status|large|feedback|auto>"), false);
                    return Command.SINGLE_SUCCESS;
                })
                .then(CommandManager.literal("start")
                        .then(CommandManager.literal("force")
                                .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                        .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiPlanHandler.start(ctx, StringArgumentType.getString(ctx, "goal"), true))))
                        .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiPlanHandler.start(ctx, StringArgumentType.getString(ctx, "goal"), false))))
                .then(CommandManager.literal("refine")
                        .then(CommandManager.argument("note", StringArgumentType.greedyString())
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiPlanHandler.refine(ctx, StringArgumentType.getString(ctx, "note")))))
                .then(CommandManager.literal("finalize")
                        .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiPlanHandler::finalize_))
                .then(CommandManager.literal("large")
                        .then(CommandManager.literal("force")
                                .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                        .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiPlanHandler.large(ctx, StringArgumentType.getString(ctx, "goal"), true))))
                        .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiPlanHandler.large(ctx, StringArgumentType.getString(ctx, "goal"), false))))
                .then(CommandManager.literal("execute")
                        .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiPlanHandler::executeCurrentStep))
                .then(CommandManager.literal("next")
                        .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiPlanHandler::nextStep))
                .then(CommandManager.literal("status")
                        .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiPlanHandler::status))
                .then(CommandManager.literal("feedback")
                        .then(CommandManager.argument("message", StringArgumentType.greedyString())
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiPlanHandler.feedback(ctx, StringArgumentType.getString(ctx, "message")))))
                .then(CommandManager.literal("auto")
                        .then(CommandManager.argument("enabled", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("true");
                                    builder.suggest("false");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiPlanHandler.setAuto(ctx, StringArgumentType.getString(ctx, "enabled"))))));

        // Phase 10: Strategy performance monitoring
        ai.then(CommandManager.literal("strategy")
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(() -> Text.literal("[AI] /bp ai strategy <status|weights|preset|compare|circuit|reset>"), false);
                    return Command.SINGLE_SUCCESS;
                })
                .then(CommandManager.literal("status")
                        .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiStrategyHandler::executeStrategyStatus))
                .then(CommandManager.literal("weights")
                        .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiStrategyHandler::executeStrategyWeights))
                .then(CommandManager.literal("preset")
                        .then(CommandManager.argument("name", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("conservative");
                                    builder.suggest("balanced");
                                    builder.suggest("aggressive");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiStrategyHandler.executeStrategyPreset(
                                        ctx,
                                        StringArgumentType.getString(ctx, "name")))))
                .then(CommandManager.literal("compare")
                        .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiStrategyHandler::executeStrategyCompare))
                .then(CommandManager.literal("circuit")
                        .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiStrategyHandler::executeStrategyCircuit)
                        .then(CommandManager.literal("reset")
                                .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiStrategyHandler::executeStrategyCircuitReset)))
                .then(CommandManager.literal("reset")
                        .executes(dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiStrategyHandler::executeStrategyReset)));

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

        src.sendFeedback(() -> Text.literal("[AI] 명령어 안내: /bp ai <chat|agent|history|status|config|localModels|plan>"), false);
        src.sendFeedback(() -> Text.literal("[AI] 설정 변경: /bp ai config"), false);

        if (cfg.isUseLocalLlm()) {
            dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiConfigHandler.listLocalModelsAsync(src, true);
        } else if (!cfg.hasApiKey()) {
            src.sendFeedback(() -> Text.literal("[AI] OpenAI API 키가 비어있습니다. /bp ai config apiKey <키>"), false);
        }
    }


    // ...existing code...
    // Tree analysis moved to AiAnalysisHandler

    /**
     * Selection 정보를 포맷팅된 문자열로 반환 (공개 유틸리티, AiAnalysisHandler로 위임)
     * 예: "cuboid 20x15x8 (2400 blocks) filled(65%) stone(45%) oak_log(30%)"
     */
    public static String getSelectionInfo(ServerPlayerEntity player) {
        return dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiAnalysisHandler.getSelectionInfo(player);
    }

    // ...existing code...
    // Strategy performance monitoring moved to AiStrategyHandler (Phase 10)
}
