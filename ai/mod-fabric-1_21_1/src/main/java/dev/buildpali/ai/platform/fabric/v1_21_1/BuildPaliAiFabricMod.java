package dev.buildpali.ai.platform.fabric.v1_21_1;

import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import net.fabricmc.api.ModInitializer;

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
        // Safe-mode init: keep AI mod loadable even when optional logic classes are missing.
        aiRuntime = null;

        // 사용자 프롬프트 오버라이드 디렉토리: <gameDir>/buildpali/ai/prompts/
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

        System.out.println("[BuildPali AI] Safe-mode initialized (commands/runtime wiring skipped).");
    }
}
