package dev.buildpali.ai.platform.fabric.v1_21_1.command;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.PromptLoader;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiContextSupport;
import java.nio.file.Path;


import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.logic.pipeline.*;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiResponse;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * /bp ai module ... 와 /bp ai pipeline ... 명령을 등록한다.
 *
 * <p>기존 /bp ai agent 등은 그대로 유지되며, 본 어댑터는 ai/logic의
 * {@link dev.buildpali.ai.logic.pipeline.BuildPipeline} 오케스트레이터를 호출한다.
 */
public final class ModuleCommands {

    private static final int DEFAULT_RECURSIVE_CYCLES = 5;
    private static final java.util.regex.Pattern NEWLINE_PATTERN = java.util.regex.Pattern.compile("\\r?\\n");
    private static final java.util.regex.Pattern COMMA_PATTERN = java.util.regex.Pattern.compile(",");

    private ModuleCommands() {}

    /** AiCommands.register 내부에서 호출하여 ai 노드에 서브커맨드를 추가. */
    public static void attach(LiteralArgumentBuilder<ServerCommandSource> aiNode) {

        // /bp ai module list
        // /bp ai module info <id>
        // /bp ai module run <id> <subGoal>
        aiNode.then(CommandManager.literal("module")
                .executes(ctx -> {
                    sendModuleHelp(ctx.getSource());
                    return Command.SINGLE_SUCCESS;
                })
                .then(CommandManager.literal("list").executes(ctx -> executeModuleList(ctx)))
                .then(CommandManager.literal("info")
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> { for (String id : ModuleRegistry.ids()) b.suggest(id); return b.buildFuture(); })
                                .executes(ctx -> executeModuleInfo(ctx, StringArgumentType.getString(ctx, "id")))))
                .then(CommandManager.literal("run")
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> { for (String id : ModuleRegistry.ids()) b.suggest(id); return b.buildFuture(); })
                                .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                        .executes(ctx -> executeModuleRun(ctx,
                                                StringArgumentType.getString(ctx, "id"),
                                                StringArgumentType.getString(ctx, "goal")))))
                .then(CommandManager.literal("run-until")
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> { for (String id : ModuleRegistry.ids()) b.suggest(id); return b.buildFuture(); })
                                .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                        .executes(ctx -> executeModuleRunUntil(ctx,
                                                StringArgumentType.getString(ctx, "id"),
                                                StringArgumentType.getString(ctx, "goal"),
                                                DEFAULT_RECURSIVE_CYCLES)))
                                .then(CommandManager.argument("maxCycles", IntegerArgumentType.integer(1, 20))
                                        .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                                .executes(ctx -> executeModuleRunUntil(ctx,
                                                        StringArgumentType.getString(ctx, "id"),
                                                        StringArgumentType.getString(ctx, "goal"),
                                                        IntegerArgumentType.getInteger(ctx, "maxCycles")))))))));

        // /bp ai pipeline list
        // /bp ai pipeline run <preset> <goal>
        // /bp ai pipeline define <name> <csv>
        aiNode.then(CommandManager.literal("pipeline")
                .executes(ctx -> {
                    sendPipelineHelp(ctx.getSource());
                    return Command.SINGLE_SUCCESS;
                })
                .then(CommandManager.literal("list").executes(ctx -> executePipelineList(ctx)))
                .then(CommandManager.literal("run")
                        .then(CommandManager.argument("preset", StringArgumentType.word())
                                .suggests((c, b) -> { for (String n : PipelinePresets.names()) b.suggest(n); return b.buildFuture(); })
                                .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                        .executes(ctx -> executePipelineRun(ctx,
                                                StringArgumentType.getString(ctx, "preset"),
                                                StringArgumentType.getString(ctx, "goal")))))
                .then(CommandManager.literal("run-until")
                        .then(CommandManager.argument("preset", StringArgumentType.word())
                                .suggests((c, b) -> { for (String n : PipelinePresets.names()) b.suggest(n); return b.buildFuture(); })
                                .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                        .executes(ctx -> executePipelineRunUntil(ctx,
                                                StringArgumentType.getString(ctx, "preset"),
                                                StringArgumentType.getString(ctx, "goal"),
                                                DEFAULT_RECURSIVE_CYCLES)))
                                .then(CommandManager.argument("maxCycles", IntegerArgumentType.integer(1, 20))
                                        .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                                .executes(ctx -> executePipelineRunUntil(ctx,
                                                        StringArgumentType.getString(ctx, "preset"),
                                                        StringArgumentType.getString(ctx, "goal"),
                                                        IntegerArgumentType.getInteger(ctx, "maxCycles"))))))))
                .then(CommandManager.literal("define")
                        .then(CommandManager.argument("name", StringArgumentType.word())
                                .then(CommandManager.argument("csv", StringArgumentType.greedyString())
                                        .executes(ctx -> executePipelineDefine(ctx,
                                                StringArgumentType.getString(ctx, "name"),
                                                StringArgumentType.getString(ctx, "csv")))))));
    }

    // ------------------------------------------------------------------
    // help

    // ------------------------------------------------------------------
    // help

    private static void sendModuleHelp(ServerCommandSource src) {
        src.sendFeedback(() -> Text.translatable("ai.module.usage.header"), false);
        src.sendFeedback(() -> Text.translatable("ai.module.usage.list"), false);
        src.sendFeedback(() -> Text.translatable("ai.module.usage.info"), false);
        src.sendFeedback(() -> Text.translatable("ai.module.usage.run"), false);
        src.sendFeedback(() -> Text.translatable("ai.module.usage.run_until"), false);
    }

    private static void sendPipelineHelp(ServerCommandSource src) {
        src.sendFeedback(() -> Text.translatable("ai.pipeline.usage.header"), false);
        src.sendFeedback(() -> Text.translatable("ai.pipeline.usage.list"), false);
        src.sendFeedback(() -> Text.translatable("ai.pipeline.usage.run"), false);
        src.sendFeedback(() -> Text.translatable("ai.pipeline.usage.run_until"), false);
        src.sendFeedback(() -> Text.translatable("ai.pipeline.usage.define"), false);
    }

    private static void sendPromptsHelp(ServerCommandSource src) {
        src.sendFeedback(() -> Text.translatable("ai.prompts.usage.header"), false);
        src.sendFeedback(() -> Text.translatable("ai.prompts.usage.list"), false);
        src.sendFeedback(() -> Text.translatable("ai.prompts.usage.reload"), false);
        src.sendFeedback(() -> Text.translatable("ai.prompts.usage.show"), false);
        src.sendFeedback(() -> Text.translatable("ai.prompts.usage.reset"), false);
        Path dir = PromptLoader.getOverrideDir();
        src.sendFeedback(() -> Text.translatable("ai.prompts.usage.folder", dir == null ? Text.translatable("ai.common.unset").getString() : dir.toString()), false);
    }

    // ------------------------------------------------------------------
    // prompts commands

    private static int executePromptsList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        List<String> ids = PromptLoader.listOverrides();
        Path dir = PromptLoader.getOverrideDir();
        src.sendFeedback(() -> Text.translatable("ai.prompts.folder_header", dir == null ? Text.translatable("ai.common.unset").getString() : dir.toString()), false);
        if (ids.isEmpty()) {
            src.sendFeedback(() -> Text.translatable("ai.prompts.no_files"), false);
        } else {
            for (String id : ids) {
                src.sendFeedback(() -> Text.translatable("ai.prompts.file_entry", id), false);
            }
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int executePromptsReload(CommandContext<ServerCommandSource> ctx) {
        PromptLoader.reload();
        ctx.getSource().sendFeedback(() -> Text.translatable("ai.prompts.cache_cleared"), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executePromptsShow(CommandContext<ServerCommandSource> ctx, String id) {
        ServerCommandSource src = ctx.getSource();
        BuildModule m = ModuleRegistry.get(id);
        if (m == null) {
            src.sendError(Text.translatable("ai.prompts.unknown_module", id));
            return 0;
        }
        // 빈 컨텍스트로 시스템 프롬프트만 조회
        String text = m.buildSystemPrompt(BuildContext.builder().build());
        src.sendFeedback(() -> Text.translatable("ai.prompts.module_prompt_header", id, text.length()), false);
        for (String line : NEWLINE_PATTERN.split(text)) {
            src.sendFeedback(() -> Text.translatable("ai.prompts.prompt_line", line), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int executePromptsReset(CommandContext<ServerCommandSource> ctx, String id) {
        PromptLoader.overridePrompt(id, null);
        ctx.getSource().sendFeedback(() -> Text.translatable("ai.prompts.override_cleared", id), false);
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // module commands

    private static int executeModuleList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        src.sendFeedback(() -> Text.translatable("ai.module.list_header", ModuleRegistry.all().size()), false);
        for (BuildModule m : ModuleRegistry.all()) {
            src.sendFeedback(() -> Text.translatable("ai.module.list_entry", m.id(), m.displayName(), m.description()), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int executeModuleInfo(CommandContext<ServerCommandSource> ctx, String id) {
        ServerCommandSource src = ctx.getSource();
        BuildModule m = ModuleRegistry.get(id);
        if (m == null) {
            src.sendError(Text.translatable("ai.prompts.unknown_module", id));
            return 0;
        }
        src.sendFeedback(() -> Text.translatable("ai.module.detail_header", m.id(), m.displayName()), false);
        if (!m.description().isEmpty()) {
            src.sendFeedback(() -> Text.translatable("ai.module.detail_desc", m.description()), false);
        }
        src.sendFeedback(() -> Text.translatable("ai.module.detail_inputs", m.requiredArtifacts()), false);
        src.sendFeedback(() -> Text.translatable("ai.module.detail_outputs", m.producedArtifacts()), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeModuleRun(CommandContext<ServerCommandSource> ctx, String id, String goal) {
        ServerCommandSource src = ctx.getSource();
        BuildModule m = ModuleRegistry.get(id);
        if (m == null) {
            src.sendError(Text.translatable("ai.prompts.unknown_module", id));
            return 0;
        }
        executePipelineCore(src, Collections.singletonList(m), goal, "module:" + id, 1);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeModuleRunUntil(CommandContext<ServerCommandSource> ctx,
                                             String id,
                                             String goal,
                                             int maxCycles) {
        ServerCommandSource src = ctx.getSource();
        BuildModule m = ModuleRegistry.get(id);
        if (m == null) {
            src.sendError(Text.translatable("ai.prompts.unknown_module", id));
            return 0;
        }
        executePipelineCore(src, Collections.singletonList(m), goal,
                "module:" + id + ":run-until", Math.max(1, maxCycles));
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // pipeline commands

    private static int executePipelineList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        src.sendFeedback(() -> Text.translatable("ai.pipeline.list_header", PipelinePresets.names().size()), false);
        for (String name : PipelinePresets.names()) {
            src.sendFeedback(() -> Text.translatable("ai.pipeline.list_entry", name, PipelinePresets.get(name)), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int executePipelineRun(CommandContext<ServerCommandSource> ctx, String preset, String goal) {
        ServerCommandSource src = ctx.getSource();
        List<BuildModule> modules = PipelinePresets.resolve(preset);
        if (modules.isEmpty()) {
            src.sendError(Text.translatable("ai.pipeline.unknown_preset", preset));
            return 0;
        }
        executePipelineCore(src, modules, goal, "pipeline:" + preset, 1);
        return Command.SINGLE_SUCCESS;
    }

    private static int executePipelineRunUntil(CommandContext<ServerCommandSource> ctx,
                                               String preset,
                                               String goal,
                                               int maxCycles) {
        ServerCommandSource src = ctx.getSource();
        List<BuildModule> modules = PipelinePresets.resolve(preset);
        if (modules.isEmpty()) {
            src.sendError(Text.translatable("ai.pipeline.unknown_preset", preset));
            return 0;
        }
        executePipelineCore(src, modules, goal,
                "pipeline:" + preset + ":run-until", Math.max(1, maxCycles));
        return Command.SINGLE_SUCCESS;
    }

    private static int executePipelineDefine(CommandContext<ServerCommandSource> ctx, String name, String csv) {
        List<String> ids = new ArrayList<>();
        for (String part : COMMA_PATTERN.split(csv)) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) ids.add(trimmed);
        }
        PipelinePresets.define(name, ids);
        ctx.getSource().sendFeedback(() -> Text.translatable("ai.pipeline.registered", name, ids), false);
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // 핵심 실행 루틴

    private static void executePipelineCore(ServerCommandSource src,
                                            List<BuildModule> modules,
                                            String goal,
                                            String label,
                                            int maxCycles) {
        ServerPlayerEntity player = src.getPlayer();
        if (player == null) {
            src.sendError(Text.translatable("ai.pipeline.player_only"));
            return;
        }
        final String playerId = player.getUuidAsString();
        final AiRuntime runtime = BuildPaliAiFabricMod.getRuntime();

        // 환경 요약 + 앵커 좌표 수집
        final String envSummary = AiContextSupport.buildContext(src);
        final int ax = player.getBlockPos().getX();
        final int ay = player.getBlockPos().getY();
        final int az = player.getBlockPos().getZ();

        var generationRequest = AiContextSupport
                .buildGenerationRequest(src, goal, ax, ay, az);
        var requestArtifactData = AiContextSupport
                .toRequestArtifact(generationRequest);

        BuildContext initial = BuildContext.builder()
                .goal(goal)
                .playerName(player.getName().getString())
                .worldId(player.getServerWorld().getRegistryKey().getValue().toString())
                .anchor(ax, ay, az)
                .biome(safeBiome(player))
                .environmentSummary(AiContextSupport
                        .appendRequestSummary(envSummary, generationRequest))
                .addArtifact("building.generation.request", new ModuleArtifact("building.generation.request", requestArtifactData))
                .build();

        // ChatFn: AiService.chatWithSystemPrompt 위임
        ChatFn chat = (sysPrompt, userPrompt, ctxHint) -> {
            if (sysPrompt == null || sysPrompt.isEmpty()) {
                return new ChatFn.ChatResult("", Collections.<String>emptyList());
            }
            try {
                AiResponse r = runtime.getService().chatWithSystemPrompt(
                        runtime.getConfig(), Collections.emptyList(), sysPrompt, userPrompt);
                return new ChatFn.ChatResult(r.rawMessage(),
                        r.commands() == null ? Collections.<String>emptyList() : r.commands());
            } catch (Exception e) {
                throw e;
            }
        };

        String cycleSuffix = maxCycles > 1 ? Text.translatable("ai.pipeline.max_cycles_suffix", maxCycles).getString() : "";
        src.sendFeedback(() -> Text.translatable("ai.pipeline.run_start", label, modules.size(), cycleSuffix), false);

        CompletableFuture.runAsync(() -> {
            BuildPipeline pipeline = new BuildPipeline(modules, chat)
                    .onModuleStart(m -> sendOnMain(src, Text.translatable("ai.pipeline.module_start", m.id(), m.displayName())))
                    .onModuleEnd(result -> {
                        String noteSuffix = result.notes().isEmpty() ? "" : " | " + String.join(" ", result.notes());
                        sendOnMain(src, Text.translatable("ai.pipeline.module_step_done", result.moduleId(), result.commands().size(), noteSuffix));
                    })
                    .onError(msg -> sendOnMain(src, Text.translatable("ai.pipeline.error", msg)));

            if (maxCycles <= 1) {
                BuildPipeline.Run run = pipeline.execute(initial);

                String cancelSuffix = run.cancelled ? Text.translatable("ai.pipeline.run_cancelled_suffix", run.failureReason).getString() : "";
                sendOnMain(src, Text.translatable("ai.pipeline.run_finish", label, run.commands.size(), cancelSuffix));

                if (!run.commands.isEmpty()) {
                    src.getServer().execute(() -> {
                        runtime.setPending(playerId, run.commands);
                        AiContextSupport.runCommands(src, run.commands, playerId);
                    });
                }
                return;
            }

            BuildPipeline.RecursiveRun recursive = pipeline.executeRecursively(initial, maxCycles,
                    (latestCtx, cycleRun, iterationIndex) -> isGoalReached(cycleRun));

            String goalSuffix = recursive.goalReached
                    ? Text.translatable("ai.pipeline.goal_reached_suffix").getString()
                    : Text.translatable("ai.pipeline.stop_reason_suffix", recursive.stopReason).getString();
            sendOnMain(src, Text.translatable("ai.pipeline.recursive_finish", label, recursive.iterations, recursive.commands.size(), goalSuffix));

            if (!recursive.commands.isEmpty()) {
                src.getServer().execute(() -> {
                    runtime.setPending(playerId, recursive.commands);
                    AiContextSupport.runCommands(src, recursive.commands, playerId);
                });
            }
        });
    }

    private static boolean isGoalReached(BuildPipeline.Run cycleRun) {
        if (cycleRun == null || cycleRun.cancelled) {
            return false;
        }

        if (cycleRun.commands.isEmpty()) {
            return true;
        }

        for (ModuleResult result : cycleRun.results) {
            if (result == null) {
                continue;
            }
            if (containsGoalMarker(result.rawResponse())) {
                return true;
            }
            for (String note : result.notes()) {
                if (containsGoalMarker(note)) {
                    return true;
                }
            }
            for (ModuleArtifact artifact : result.artifacts().values()) {
                if (artifact != null && containsGoalMarker(artifact.summary())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean containsGoalMarker(String text) {
        if (text == null) {
            return false;
        }
        String normalized = text.toLowerCase(Locale.ROOT);
        return normalized.contains("goal_reached")
                || normalized.contains("goal reached")
                || normalized.contains("목표달성")
                || normalized.contains("목표 달성")
                || normalized.contains("완료됨")
                || normalized.contains("all done");
    }

    private static void sendOnMain(ServerCommandSource src, String msg) {
        try {
            src.getServer().execute(() -> src.sendFeedback(() -> Text.literal(msg), false));
        } catch (Exception ignored) {
        }
    }

    private static void sendOnMain(ServerCommandSource src, Text msg) {
        try {
            src.getServer().execute(() -> src.sendFeedback(() -> msg, false));
        } catch (Exception ignored) {
        }
    }

    private static String safeBiome(ServerPlayerEntity p) {
        try {
            return p.getServerWorld().getBiome(p.getBlockPos()).getKey()
                    .map(k -> k.getValue().toString()).orElse("");
        } catch (Exception e) {
            return "";
        }
    }
}

