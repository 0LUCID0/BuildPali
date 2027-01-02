package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.BuildModule;
import dev.buildpali.ai.logic.pipeline.BuildPipeline;
import dev.buildpali.ai.logic.pipeline.ChatFn;
import dev.buildpali.ai.logic.pipeline.ModuleArtifact;
import dev.buildpali.ai.logic.pipeline.ModuleResult;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiResponse;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiContextSupport;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.FabricBlockRegistryQuery;
import dev.buildpali.core.logic.texture.CoreTexturePaletteQuery;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Handles asynchronous pipeline and module execution via {@link BuildPipeline}.
 */
public final class ModulePipelineExecutor {

    private ModulePipelineExecutor() {}

    public static void executePipelineCore(ServerCommandSource src,
                                           List<BuildModule> modules,
                                           String goal,
                                           String label,
                                           int maxCycles) {
        ServerPlayerEntity player = src.getPlayer();
        if (player == null) {
            src.sendError(LocalizationService.translated("ai.common.players_only"));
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
                .registryQuery(new FabricBlockRegistryQuery(safeBiome(player)))
                .textureQuery(new CoreTexturePaletteQuery())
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

        String cycleSuffix = maxCycles > 1 ? LocalizationService.translated("ai.pipeline.max_cycles_suffix", maxCycles).getString() : "";
        src.sendFeedback(() -> LocalizationService.translated("ai.pipeline.run_start", label, modules.size(), cycleSuffix), false);

        CompletableFuture.runAsync(() -> {
            BuildPipeline pipeline = new BuildPipeline(modules, chat)
                    .onModuleStart(m -> sendOnMain(src, LocalizationService.translated("ai.pipeline.module_start", m.id(), m.displayName())))
                    .onModuleEnd(result -> {
                        String noteSuffix = result.notes().isEmpty() ? "" : " | " + String.join(" ", result.notes());
                        sendOnMain(src, LocalizationService.translated("ai.pipeline.module_step_done", result.moduleId(), result.commands().size(), noteSuffix));
                    })
                    .onError(msg -> sendOnMain(src, LocalizationService.translated("ai.pipeline.error", msg)));

            if (maxCycles <= 1) {
                BuildPipeline.Run run = pipeline.execute(initial);

                String cancelSuffix = run.cancelled ? LocalizationService.translated("ai.pipeline.run_canceled_suffix", run.failureReason).getString() : "";
                sendOnMain(src, LocalizationService.translated("ai.pipeline.run_finish", label, run.commands.size(), cancelSuffix));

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
                    ? LocalizationService.translated("ai.pipeline.goal_reached_suffix").getString()
                    : LocalizationService.translated("ai.pipeline.stop_reason_suffix", recursive.stopReason).getString();
            sendOnMain(src, LocalizationService.translated("ai.pipeline.recursive_finish", label, recursive.iterations, recursive.commands.size(), goalSuffix));

            if (!recursive.commands.isEmpty()) {
                src.getServer().execute(() -> {
                    runtime.setPending(playerId, recursive.commands);
                    AiContextSupport.runCommands(src, recursive.commands, playerId);
                });
            }
        });
    }

    public static boolean isGoalReached(BuildPipeline.Run cycleRun) {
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

    public static boolean containsGoalMarker(String text) {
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

    public static void sendOnMain(ServerCommandSource src, String msg) {
        try {
            src.getServer().execute(() -> src.sendFeedback(() -> Text.literal(msg), false));
        } catch (Exception ignored) {
        }
    }

    public static void sendOnMain(ServerCommandSource src, Text msg) {
        try {
            src.getServer().execute(() -> src.sendFeedback(() -> msg, false));
        } catch (Exception ignored) {
        }
    }

    public static String safeBiome(ServerPlayerEntity p) {
        try {
            return p.getServerWorld().getBiome(p.getBlockPos()).getKey()
                    .map(k -> k.getValue().toString()).orElse("");
        } catch (Exception e) {
            return "";
        }
    }
}
