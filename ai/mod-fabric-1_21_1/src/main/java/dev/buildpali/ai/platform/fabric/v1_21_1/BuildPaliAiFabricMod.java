package dev.buildpali.ai.platform.fabric.v1_21_1;

import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/**
 * Fabric entrypoint for BuildPali AI module (1.21.1).
 * Registers /bp ai commands separately from core mod.
 */
public class BuildPaliAiFabricMod implements ModInitializer {

    private static final String DIR_BUILDPALI = "buildpali";
    private static final String DIR_AI = "ai";
    private static final String DIR_PROMPTS = "prompts";
    private static AiRuntime aiRuntime;

    public static AiRuntime getRuntime() {
        return aiRuntime;
    }

    @Override
    public void onInitialize() {
        // 1. 사용자 프롬프트 오버라이드 디렉토리: <gameDir>/buildpali/ai/prompts/
        try {
            java.nio.file.Path promptsDir = net.fabricmc.loader.api.FabricLoader.getInstance()
                    .getGameDir().resolve(DIR_BUILDPALI).resolve(DIR_AI).resolve(DIR_PROMPTS);
            java.nio.file.Files.createDirectories(promptsDir);

            // PromptLoader는 선택적으로 연결한다. 클래스가 빠져도 모드 초기화는 계속 진행한다.
            try {
                Class<?> promptLoaderClass = Class.forName("dev.buildpali.ai.logic.pipeline.PromptLoader");
                java.lang.reflect.Method setOverrideDir = promptLoaderClass.getMethod(
                        "setOverrideDir", java.nio.file.Path.class);
                setOverrideDir.invoke(null, promptsDir);
            } catch (ClassNotFoundException | NoClassDefFoundError e) {
                System.err.println("[BuildPali AI] PromptLoader not found. Prompt override disabled.");
            }
        } catch (Exception ignored) {
        }

        // 2. AiRuntime 초기화 (config 디렉토리 기반)
        try {
            java.nio.file.Path configDir = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir();
            aiRuntime = new AiRuntime(configDir);
            System.out.println("[BuildPali AI] AiRuntime initialized.");
        } catch (Throwable e) {
            System.err.println("[BuildPali AI] Failed to initialize AiRuntime: " + e.getMessage());
            aiRuntime = null;
        }

        // 3. 커맨드 등록 (/bp ai ...)
        if (aiRuntime != null) {
            CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
                dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommands.register(dispatcher);
            });
            System.out.println("[BuildPali AI] Commands registered.");
        } else {
            System.err.println("[BuildPali AI] Skipping command registration (runtime unavailable).");
        }

        // 4. 플레이어 접속 시 가이드 메시지 (로컬 LLM 목록 포함)
        if (aiRuntime != null) {
            ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
                try {
                    net.minecraft.server.network.ServerPlayerEntity player = handler.getPlayer();
                    if (player == null) return;
                    if (!aiRuntime.markJoinGuideShown(player.getUuidAsString())) return;
                    // 비동기로 로컬 LLM 목록을 가져와서 접속 안내 표시
                    server.execute(() -> {
                        player.sendMessage(
                            net.minecraft.text.Text.literal("§6[BuildPali AI] §f/bp ai <chat|agent|status|config|plan> 로 AI를 사용하세요."),
                            false
                        );
                        // 로컬 모델 목록 초기 로드 (Ollama)
                        java.util.concurrent.CompletableFuture.runAsync(() -> {
                            try {
                                java.util.List<String> models =
                                    dev.buildpali.ai.platform.fabric.v1_21_1.command.support.LocalModelCache.refreshLocalModelCache();
                                if (!models.isEmpty()) {
                                    server.execute(() -> player.sendMessage(
                                        net.minecraft.text.Text.literal("§7[AI] 로컬 모델 (" + models.size() + "개): §f"
                                            + String.join(", ", models.subList(0, Math.min(3, models.size())))
                                            + (models.size() > 3 ? " +" + (models.size() - 3) + "개" : "")),
                                        false
                                    ));
                                }
                            } catch (Throwable ignored) {}
                        });
                    });
                } catch (Throwable ignored) {}
            });
        }

        // 5. Register Platform Scorer and register AI WebSocket packet handler using BridgeClientRegistry
        dev.buildpali.ai.logic.analysis.evaluation.PlatformScorerRegistry.setScorer(
            new dev.buildpali.ai.platform.fabric.v1_21_1.network.FabricBuildScorer()
        );
        dev.buildpali.ai.logic.analysis.evaluation.AiAuditBridgeHandler.register();

        System.out.println("[BuildPali AI] Initialized.");
    }
}
