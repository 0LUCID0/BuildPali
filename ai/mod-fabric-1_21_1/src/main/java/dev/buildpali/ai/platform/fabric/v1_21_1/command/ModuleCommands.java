package dev.buildpali.ai.platform.fabric.v1_21_1.command;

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
import java.util.concurrent.CompletableFuture;

/**
 * /bp ai module ... 와 /bp ai pipeline ... 명령을 등록한다.
 *
 * <p>기존 /bp ai agent 등은 그대로 유지되며, 본 어댑터는 ai/logic의
 * {@link dev.buildpali.ai.logic.pipeline.BuildPipeline} 오케스트레이터를 호출한다.
 */
public final class ModuleCommands {

    private static final int DEFAULT_RECURSIVE_CYCLES = 5;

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

    private static void sendModuleHelp(ServerCommandSource src) {
        src.sendFeedback(() -> Text.literal("§6[AI] /bp ai module <list|info|run>"), false);
        src.sendFeedback(() -> Text.literal("  list           - 사용 가능한 모듈 목록"), false);
        src.sendFeedback(() -> Text.literal("  info <id>      - 모듈 상세 정보"), false);
        src.sendFeedback(() -> Text.literal("  run <id> <goal>- 단일 모듈 실행"), false);
        src.sendFeedback(() -> Text.literal("  run-until <id> [maxCycles] <goal> - 목표 달성까지 반복 실행"), false);
    }

    private static void sendPipelineHelp(ServerCommandSource src) {
        src.sendFeedback(() -> Text.literal("§6[AI] /bp ai pipeline <list|run|define>"), false);
        src.sendFeedback(() -> Text.literal("  list                   - 프리셋 목록"), false);
        src.sendFeedback(() -> Text.literal("  run <preset> <goal>    - 프리셋 실행"), false);
        src.sendFeedback(() -> Text.literal("  run-until <preset> [maxCycles] <goal> - 목표 달성까지 반복 실행"), false);
        src.sendFeedback(() -> Text.literal("  define <name> <csv>    - 새 프리셋 등록 (예: my=terrain,building,decoration)"), false);
    }

    private static void sendPromptsHelp(ServerCommandSource src) {
        src.sendFeedback(() -> Text.literal("§6[AI] /bp ai prompts <list|reload|show|reset>"), false);
        src.sendFeedback(() -> Text.literal("  list           - 사용자 오버라이드 파일 목록"), false);
        src.sendFeedback(() -> Text.literal("  reload         - 프롬프트 캐시 비우기 (핫리로드)"), false);
        src.sendFeedback(() -> Text.literal("  show <id>      - 모듈에 적용 중인 프롬프트 출력"), false);
        src.sendFeedback(() -> Text.literal("  reset <id>     - 인메모리 오버라이드 제거"), false);
        java.nio.file.Path dir = dev.buildpali.ai.logic.pipeline.PromptLoader.getOverrideDir();
        src.sendFeedback(() -> Text.literal("  §7오버라이드 폴더: " + (dir == null ? "(미설정)" : dir.toString())), false);
    }

    // ------------------------------------------------------------------
    // prompts commands

    private static int executePromptsList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        java.util.List<String> ids = dev.buildpali.ai.logic.pipeline.PromptLoader.listOverrides();
        java.nio.file.Path dir = dev.buildpali.ai.logic.pipeline.PromptLoader.getOverrideDir();
        src.sendFeedback(() -> Text.literal("§6[AI] 오버라이드 폴더: §f" + (dir == null ? "(미설정)" : dir.toString())), false);
        if (ids.isEmpty()) {
            src.sendFeedback(() -> Text.literal("§7  (오버라이드 .md 파일 없음)"), false);
        } else {
            for (String id : ids) {
                src.sendFeedback(() -> Text.literal("  §a✓ " + id + ".md"), false);
            }
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int executePromptsReload(CommandContext<ServerCommandSource> ctx) {
        dev.buildpali.ai.logic.pipeline.PromptLoader.reload();
        ctx.getSource().sendFeedback(() -> Text.literal("§a[AI] 프롬프트 캐시를 비웠습니다. (다음 호출부터 재로드됨)"), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executePromptsShow(CommandContext<ServerCommandSource> ctx, String id) {
        ServerCommandSource src = ctx.getSource();
        BuildModule m = ModuleRegistry.get(id);
        if (m == null) {
            src.sendError(Text.literal("[AI] 알 수 없는 모듈: " + id));
            return 0;
        }
        // 빈 컨텍스트로 시스템 프롬프트만 조회
        String text = m.buildSystemPrompt(dev.buildpali.ai.logic.pipeline.BuildContext.builder().build());
        src.sendFeedback(() -> Text.literal("§6[AI] 모듈 " + id + " 프롬프트 (" + text.length() + "자)"), false);
        for (String line : text.split("\\r?\\n")) {
            src.sendFeedback(() -> Text.literal("  §7" + line), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int executePromptsReset(CommandContext<ServerCommandSource> ctx, String id) {
        dev.buildpali.ai.logic.pipeline.PromptLoader.overridePrompt(id, null);
        ctx.getSource().sendFeedback(() -> Text.literal("§a[AI] 인메모리 오버라이드 제거됨: " + id), false);
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // module commands

    private static int executeModuleList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        src.sendFeedback(() -> Text.literal("§6[AI] 등록된 모듈 (" + ModuleRegistry.all().size() + ")"), false);
        for (BuildModule m : ModuleRegistry.all()) {
            src.sendFeedback(() -> Text.literal("  §e" + m.id() + "§7 - " + m.displayName()
                    + (m.description().isEmpty() ? "" : " §8(" + m.description() + ")")), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int executeModuleInfo(CommandContext<ServerCommandSource> ctx, String id) {
        ServerCommandSource src = ctx.getSource();
        BuildModule m = ModuleRegistry.get(id);
        if (m == null) {
            src.sendError(Text.literal("[AI] 알 수 없는 모듈: " + id));
            return 0;
        }
        src.sendFeedback(() -> Text.literal("§6[AI] 모듈: " + m.id() + " (" + m.displayName() + ")"), false);
        if (!m.description().isEmpty()) {
            src.sendFeedback(() -> Text.literal("  설명: " + m.description()), false);
        }
        src.sendFeedback(() -> Text.literal("  필요 입력: " + m.requiredArtifacts()), false);
        src.sendFeedback(() -> Text.literal("  산출 아티팩트: " + m.producedArtifacts()), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeModuleRun(CommandContext<ServerCommandSource> ctx, String id, String goal) {
        ServerCommandSource src = ctx.getSource();
        BuildModule m = ModuleRegistry.get(id);
        if (m == null) {
            src.sendError(Text.literal("[AI] 알 수 없는 모듈: " + id));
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
            src.sendError(Text.literal("[AI] 알 수 없는 모듈: " + id));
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
        src.sendFeedback(() -> Text.literal("§6[AI] 파이프라인 프리셋 (" + PipelinePresets.names().size() + ")"), false);
        for (String name : PipelinePresets.names()) {
            src.sendFeedback(() -> Text.literal("  §e" + name + "§7 - " + PipelinePresets.get(name)), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int executePipelineRun(CommandContext<ServerCommandSource> ctx, String preset, String goal) {
        ServerCommandSource src = ctx.getSource();
        List<BuildModule> modules = PipelinePresets.resolve(preset);
        if (modules.isEmpty()) {
            src.sendError(Text.literal("[AI] 알 수 없는 프리셋: " + preset));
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
            src.sendError(Text.literal("[AI] 알 수 없는 프리셋: " + preset));
            return 0;
        }
        executePipelineCore(src, modules, goal,
                "pipeline:" + preset + ":run-until", Math.max(1, maxCycles));
        return Command.SINGLE_SUCCESS;
    }

    private static int executePipelineDefine(CommandContext<ServerCommandSource> ctx, String name, String csv) {
        List<String> ids = new ArrayList<>();
        for (String part : csv.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) ids.add(trimmed);
        }
        PipelinePresets.define(name, ids);
        ctx.getSource().sendFeedback(() -> Text.literal("§a[AI] 프리셋 '" + name + "' 등록됨: " + ids), false);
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
            src.sendError(Text.literal("[AI] 플레이어만 실행할 수 있습니다."));
            return;
        }
        final String playerId = player.getUuidAsString();
        final AiRuntime runtime = BuildPaliAiFabricMod.getRuntime();

        // 환경 요약 + 앵커 좌표 수집
        final String envSummary = dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiContextSupport.buildContext(src);
        final int ax = player.getBlockPos().getX();
        final int ay = player.getBlockPos().getY();
        final int az = player.getBlockPos().getZ();

        var generationRequest = dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiContextSupport
                .buildGenerationRequest(src, goal, ax, ay, az);
        var requestArtifactData = dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiContextSupport
                .toRequestArtifact(generationRequest);

        BuildContext initial = BuildContext.builder()
                .goal(goal)
                .playerName(player.getName().getString())
                .worldId(player.getServerWorld().getRegistryKey().getValue().toString())
                .anchor(ax, ay, az)
                .biome(safeBiome(player))
                .environmentSummary(dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiContextSupport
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

        src.sendFeedback(() -> Text.literal("§6[AI] " + label + " 실행 시작 - 모듈 " + modules.size() + "개"
                + (maxCycles > 1 ? " | 최대 " + maxCycles + "회 반복" : "")), false);

        CompletableFuture.runAsync(() -> {
            BuildPipeline pipeline = new BuildPipeline(modules, chat)
                    .onModuleStart(m -> sendOnMain(src, "§e[AI] ▶ 모듈 시작: " + m.id() + " (" + m.displayName() + ")"))
                    .onModuleEnd(result -> {
                        sendOnMain(src, "§7[AI] ✓ " + result.moduleId()
                                + " - 명령 " + result.commands().size() + "개"
                                + (result.notes().isEmpty() ? "" : " | " + String.join(" ", result.notes())));
                    })
                    .onError(msg -> sendOnMain(src, "§c[AI] ✗ " + msg));

            if (maxCycles <= 1) {
                BuildPipeline.Run run = pipeline.execute(initial);

                sendOnMain(src, "§6[AI] " + label + " 종료 - 누적 명령 " + run.commands.size() + "개"
                        + (run.cancelled ? " §c(중단: " + run.failureReason + ")" : ""));

                if (!run.commands.isEmpty()) {
                    src.getServer().execute(() -> {
                        runtime.setPending(playerId, run.commands);
                        dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiContextSupport.runCommands(src, run.commands, playerId);
                    });
                }
                return;
            }

            BuildPipeline.RecursiveRun recursive = pipeline.executeRecursively(initial, maxCycles,
                    (latestCtx, cycleRun, iterationIndex) -> isGoalReached(cycleRun));

            sendOnMain(src, "§6[AI] " + label + " 종료 - 반복 " + recursive.iterations + "회, 누적 명령 "
                    + recursive.commands.size() + "개"
                    + (recursive.goalReached ? " §a(목표 달성)" : " §e(종료: " + recursive.stopReason + ")"));

            if (!recursive.commands.isEmpty()) {
                src.getServer().execute(() -> {
                    runtime.setPending(playerId, recursive.commands);
                    dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiContextSupport.runCommands(src, recursive.commands, playerId);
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
        String normalized = text.toLowerCase();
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

    private static String safeBiome(ServerPlayerEntity p) {
        try {
            return p.getServerWorld().getBiome(p.getBlockPos()).getKey()
                    .map(k -> k.getValue().toString()).orElse("");
        } catch (Exception e) {
            return "";
        }
    }
}

