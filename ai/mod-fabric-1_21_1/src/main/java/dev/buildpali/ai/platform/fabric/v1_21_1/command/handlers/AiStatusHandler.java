package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiConfig;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.List;

/**
 * 상태 조회 명령 핸들러 (/bp ai status)
 *
 * 책임:
 * - AI 시스템 상태 표시 (모드, 모델, API 설정)
 * - 생성 설정 표시 (온도, 토큰 한계)
 * - 지능 기능 상태 표시 (CoT, FewShot)
 * - 실행 설정 표시 (자동 실행, 대기 명령어)
 * - 캐시 설정 표시 (로컬 LLM)
 */
public final class AiStatusHandler {
    private AiStatusHandler() {
    }

    private static AiRuntime getRuntime() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    /**
     * /bp ai status - 전체 AI 시스템 상태 표시
     */
    public static int executeStatus(CommandContext<ServerCommandSource> ctx) {
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();
        ServerCommandSource src = ctx.getSource();

        int pending = getPendingCommandCount(src);
        String aiMode = getAiMode(cfg);
        String modelName = getModelName(cfg);
        String apiStatus = getApiStatus(cfg);

        // Header
        src.sendFeedback(() -> Text.literal("§6═══════════════════════════════════"), false);
        src.sendFeedback(() -> Text.literal("§6[AI] BuildPali AI 상태"), false);
        src.sendFeedback(() -> Text.literal("§6═══════════════════════════════════"), false);

        // Model Settings
        src.sendFeedback(() -> Text.literal("§e[모델 설정]"), false);
        src.sendFeedback(() -> Text.literal("  모드: §f" + aiMode), false);
        src.sendFeedback(() -> Text.literal("  모델: §f" + modelName), false);
        if (cfg.isUseLocalLlm()) {
            src.sendFeedback(() -> Text.literal("  URL: §f" + cfg.getLocalLlmUrl()), false);
        } else {
            src.sendFeedback(() -> Text.literal("  API 키: §f" + apiStatus), false);
        }

        // Generation Settings
        displayGenerationSettings(src, cfg);

        // Intelligence Features
        displayIntelligenceFeatures(src, cfg);

        // Execution Settings
        displayExecutionSettings(src, pending);

        // Cache Settings (for local LLM)
        if (cfg.isUseLocalLlm()) {
            displayCacheSettings(src, cfg);
        }

        // Footer
        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.literal("§7설정 파일: " + rt.getLoader().getConfigPath()), false);
        src.sendFeedback(() -> Text.literal("§7변경: /bp ai config <설정> <값>"), false);
        src.sendFeedback(() -> Text.literal("§6═══════════════════════════════════"), false);

        return Command.SINGLE_SUCCESS;
    }

    /**
     * 대기 중인 명령어 개수 조회
     */
    private static int getPendingCommandCount(ServerCommandSource source) {
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            return 0;
        }
        List<String> cmds = getRuntime().peekPending(player.getUuidAsString());
        return cmds == null ? 0 : cmds.size();
    }

    /**
     * AI 모드 결정 (로컬 LLM vs OpenAI)
     */
    private static String getAiMode(AiConfig cfg) {
        return cfg.isUseLocalLlm() ? "로컬 LLM" : "OpenAI";
    }

    /**
     * 현재 모델명 조회
     */
    private static String getModelName(AiConfig cfg) {
        return cfg.isUseLocalLlm()
                ? cfg.getLocalLlmModel()
                : cfg.getModel();
    }

    /**
     * API 상태 조회
     */
    private static String getApiStatus(AiConfig cfg) {
        return cfg.isUseLocalLlm()
                ? cfg.getLocalLlmUrl()
                : (cfg.hasApiKey() ? "✓ 설정됨" : "✗ 미설정");
    }

    /**
     * 생성 설정 표시 (Temperature, MaxTokens)
     */
    private static void displayGenerationSettings(ServerCommandSource src, AiConfig cfg) {
        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.literal("§e[생성 설정]"), false);

        double temp = cfg.getTemperature();
        String tempDesc = temp < 0.3 ? "정확" : temp < 0.7 ? "균형" : "창의적";
        src.sendFeedback(() -> Text.literal(String.format(
                "  Temperature: §f%.1f §7(%s)", temp, tempDesc)), false);

        int tokens = cfg.getMaxTokens();
        String tokenDesc = tokens < 512 ? "작음" : tokens < 1024 ? "중간" : tokens < 2048 ? "큼" : "매우 큼";
        src.sendFeedback(() -> Text.literal(String.format(
                "  Max Tokens: §f%d §7(%s)", tokens, tokenDesc)), false);
    }

    /**
     * 지능 기능 상태 표시 (CoT, FewShot)
     */
    private static void displayIntelligenceFeatures(ServerCommandSource src, AiConfig cfg) {
        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.literal("§e[지능 기능]"), false);
        src.sendFeedback(() -> Text.literal("  Chain of Thought: " +
                (cfg.isEnableChainOfThought() ? "§a✓ 활성화" : "§7✗ 비활성화")), false);
        src.sendFeedback(() -> Text.literal("  Few-Shot Learning: " +
                (cfg.isEnableFewShot() ? "§a✓ 활성화" : "§7✗ 비활성화")), false);
    }

    /**
     * 실행 설정 표시 (자동 실행, 대기 명령어)
     */
    private static void displayExecutionSettings(ServerCommandSource src, int pendingCount) {
        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.literal("§e[실행 설정]"), false);
        AiConfig cfg = getRuntime().getConfig();
        src.sendFeedback(() -> Text.literal("  자동 실행: " +
                (cfg.isAutoExecute() ? "§a✓ ON" : "§7✗ OFF")), false);
        src.sendFeedback(() -> Text.literal("  대기 중인 명령어: §f" + pendingCount + "개"), false);
    }

    /**
     * 캐시 설정 표시 (로컬 LLM용)
     */
    private static void displayCacheSettings(ServerCommandSource src, AiConfig cfg) {
        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.literal("§e[캐시 설정]"), false);
        src.sendFeedback(() -> Text.literal("  모델 목록 캐시 TTL: §f" + cfg.getLocalModelsCacheTtlSeconds() + "초"), false);
    }
}

