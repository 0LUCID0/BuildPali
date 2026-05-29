package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;

import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiConfig;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.LocalModelCache;

import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * /bp ai config 서브커맨드 핸들러.
 * <p>이전에 {@code AiCommands}에 인라인되어 있던 함수를 이전했다.
 * 호출자는 {@code AiCommands.register}의 람다에서 본 클래스의 정적 메서드를 참조한다.
 */
public final class AiConfigHandler {

    private AiConfigHandler() {}

    private static AiRuntime rt() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    public static int help(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        src.sendFeedback(() -> Text.literal("[AI] 설정 명령어:"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config useLocal <true|false> - 로컬 LLM 사용 여부"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config model <모델명> - OpenAI 모델 (gpt-4o, o1-preview, o1-mini)"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config localModel <모델명> - 로컬 모델"), false);
        src.sendFeedback(() -> Text.literal("    예: llama2 또는 \"llama2:latest\" (콜론 포함시 따옴표 필수)"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config apiKey <API키> - OpenAI API 키"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config temperature <0.0~1.0> - 창의성 (0=정확, 1=창의)"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config maxTokens <숫자> - 최대 토큰 (512-4096)"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config autoExecute <true|false> - 자동 실행"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config chainOfThought <true|false> - 사고 과정 추론 (권장)"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config fewShot <true|false> - 예제 학습 활성화 (권장)"), false);
        src.sendFeedback(() -> Text.literal("  /bp ai config localCacheTtl <초> - 로컬 모델 목록 캐시 TTL"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int setUseLocal(CommandContext<ServerCommandSource> ctx, String enabled) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();
        boolean useLocal = "true".equalsIgnoreCase(enabled);
        cfg.setUseLocalLlm(useLocal);
        r.saveConfig();
        src.sendFeedback(() -> Text.literal(
                "[AI] 로컬 LLM: " + (useLocal ? "활성화 (mistral)" : "비활성화 (OpenAI)")), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int setModel(CommandContext<ServerCommandSource> ctx, String modelName) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        r.getConfig().setModel(modelName);
        r.saveConfig();
        src.sendFeedback(() -> Text.literal("[AI] OpenAI 모델 변경: " + modelName), false);
        src.sendFeedback(() -> Text.literal("[AI] 참고: gpt-4o (추천), gpt-4 (느림), gpt-3.5-turbo (저비용)"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int setLocalModel(CommandContext<ServerCommandSource> ctx, String modelName) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        String trimmed = normalizeModelName(modelName);
        if (trimmed.isEmpty()) {
            src.sendError(Text.literal("[AI] 로컬 모델명이 비어있습니다."));
            return 0;
        }
        r.getConfig().setLocalLlmModel(trimmed);
        r.saveConfig();
        src.sendFeedback(() -> Text.literal("[AI] 로컬 모델 변경: " + trimmed), false);
        src.sendFeedback(() -> Text.literal("[AI] Ollama에서 다운로드: ollama pull " + trimmed), false);
        src.sendFeedback(() -> Text.literal("[AI] 콜론 포함 모델명(예: llama2:latest)은 따옴표로 감싸주세요"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int setApiKey(CommandContext<ServerCommandSource> ctx, String apiKey) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        r.getConfig().setOpenAiApiKey(apiKey);
        r.saveConfig();
        String masked = apiKey.length() > 10 ? apiKey.substring(0, 10) + "..." : "***";
        src.sendFeedback(() -> Text.literal("[AI] OpenAI API 키 설정: " + masked), false);
        src.sendFeedback(() -> Text.literal("[AI] /bp ai config useLocal false 로 OpenAI 모드 활성화"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int setTemperature(CommandContext<ServerCommandSource> ctx, String tempStr) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        try {
            double temp = Double.parseDouble(tempStr);
            if (temp < 0 || temp > 1) {
                src.sendError(Text.literal("[AI] 온도는 0.0~1.0 사이여야 합니다."));
                return 0;
            }
            r.getConfig().setTemperature(temp);
            r.saveConfig();
            src.sendFeedback(() -> Text.literal(
                    "[AI] 온도 변경: " + temp + " (0=정확함, 0.5=균형, 1=창의적)"), false);
            return Command.SINGLE_SUCCESS;
        } catch (NumberFormatException e) {
            src.sendError(Text.literal("[AI] 유효한 숫자를 입력하세요 (예: 0.4)"));
            return 0;
        }
    }

    public static int setAutoExecute(CommandContext<ServerCommandSource> ctx, String enabled) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        boolean autoExec = "true".equalsIgnoreCase(enabled);
        r.getConfig().setAutoExecute(autoExec);
        r.saveConfig();
        src.sendFeedback(() -> Text.literal(
                "[AI] 자동 실행: " + (autoExec ? "활성화" : "비활성화 (승인 필요)")), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int setLocalCacheTtl(CommandContext<ServerCommandSource> ctx, String secondsStr) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        try {
            long seconds = Long.parseLong(secondsStr);
            if (seconds < 0 || seconds > 86400) {
                src.sendError(Text.literal("[AI] TTL은 0~86400초 사이여야 합니다."));
                return 0;
            }
            r.getConfig().setLocalModelsCacheTtlSeconds(seconds);
            r.saveConfig();
            src.sendFeedback(() -> Text.literal("[AI] 로컬 모델 캐시 TTL 변경: " + seconds + "초"), false);
            return Command.SINGLE_SUCCESS;
        } catch (NumberFormatException e) {
            src.sendError(Text.literal("[AI] 유효한 숫자를 입력하세요 (예: 300)"));
            return 0;
        }
    }

    public static int setMaxTokens(CommandContext<ServerCommandSource> ctx, String tokensStr) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        try {
            int tokens = Integer.parseInt(tokensStr);
            if (tokens < 128 || tokens > 16384) {
                src.sendError(Text.literal("[AI] maxTokens는 128~16384 사이여야 합니다."));
                return 0;
            }
            r.getConfig().setMaxTokens(tokens);
            r.saveConfig();
            String sizeDesc;
            if (tokens <= 512) sizeDesc = "작은 구조물";
            else if (tokens <= 1024) sizeDesc = "중간 구조물";
            else if (tokens <= 2048) sizeDesc = "큰 구조물";
            else sizeDesc = "거대 프로젝트";
            src.sendFeedback(() -> Text.literal(
                    "[AI] 최대 토큰 변경: " + tokens + " (" + sizeDesc + ")"), false);
            return Command.SINGLE_SUCCESS;
        } catch (NumberFormatException e) {
            src.sendError(Text.literal("[AI] 유효한 숫자를 입력하세요 (예: 1024)"));
            return 0;
        }
    }

    public static int setChainOfThought(CommandContext<ServerCommandSource> ctx, String enabled) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        boolean enable = "true".equalsIgnoreCase(enabled);
        r.getConfig().setEnableChainOfThought(enable);
        r.saveConfig();
        src.sendFeedback(() -> Text.literal(
                "[AI] Chain of Thought (사고 과정 추론): " +
                (enable ? "활성화 - AI가 계획을 먼저 수립합니다" : "비활성화")), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int setFewShot(CommandContext<ServerCommandSource> ctx, String enabled) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        boolean enable = "true".equalsIgnoreCase(enabled);
        r.getConfig().setEnableFewShot(enable);
        r.saveConfig();
        src.sendFeedback(() -> Text.literal(
                "[AI] Few-Shot Learning (예제 학습): " +
                (enable ? "활성화 - AI가 예제로부터 학습합니다" : "비활성화")), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int listLocalModels(CommandContext<ServerCommandSource> ctx) {
        listLocalModelsAsync(ctx.getSource(), true);
        return Command.SINGLE_SUCCESS;
    }

    public static void listLocalModelsAsync(ServerCommandSource src, boolean showHeader) {
        var server = src.getServer();
        if (showHeader) {
            src.sendFeedback(() -> Text.literal("[AI] 로컬 LLM 목록 조회 중..."), false);
        }
        CompletableFuture.runAsync(() -> {
            List<String> models = LocalModelCache.refreshLocalModelCache();
            server.execute(() -> {
                if (models.isEmpty()) {
                    src.sendFeedback(() -> Text.literal("[AI] 로컬 모델이 없습니다. (예: ollama pull mistral)"), false);
                    return;
                }
                if (showHeader) {
                    src.sendFeedback(() -> Text.literal("[AI] 로컬 모델 목록:"), false);
                }
                for (String m : models) {
                    src.sendFeedback(() -> Text.literal(" - " + m), false);
                }
            });
        });
    }

    public static String normalizeModelName(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        if (trimmed.length() >= 2) {
            char first = trimmed.charAt(0);
            char last = trimmed.charAt(trimmed.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
            }
        }
        return trimmed;
    }
}

