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
 * /bp ai status 명령 핸들러. 모든 사용자 대상 텍스트는 lang 파일에 있는 i18n 키를 통해 전달한다.
 */
public final class AiStatusHandler {
    private AiStatusHandler() {}

    private static AiRuntime getRuntime() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    public static int executeStatus(CommandContext<ServerCommandSource> ctx) {
        AiRuntime rt = getRuntime();
        AiConfig cfg = rt.getConfig();
        ServerCommandSource src = ctx.getSource();

        int pending = getPendingCommandCount(src);

        src.sendFeedback(() -> Text.translatable("ai.status.divider"), false);
        src.sendFeedback(() -> Text.translatable("ai.status.title"), false);
        src.sendFeedback(() -> Text.translatable("ai.status.divider"), false);

        src.sendFeedback(() -> Text.translatable("ai.status.section.model"), false);
        src.sendFeedback(() -> Text.translatable("ai.status.mode",
                Text.translatable(cfg.isUseLocalLlm() ? "ai.status.mode.local" : "ai.status.mode.openai")), false);
        src.sendFeedback(() -> Text.translatable("ai.status.model",
                cfg.isUseLocalLlm() ? cfg.getLocalLlmModel() : cfg.getModel()), false);
        if (cfg.isUseLocalLlm()) {
            src.sendFeedback(() -> Text.translatable("ai.status.url", cfg.getLocalLlmUrl()), false);
        } else {
            src.sendFeedback(() -> Text.translatable("ai.status.api_key",
                    Text.translatable(cfg.hasApiKey() ? "ai.status.api.set" : "ai.status.api.unset")), false);
        }

        displayGenerationSettings(src, cfg);
        displayIntelligenceFeatures(src, cfg);
        displayExecutionSettings(src, cfg, pending);

        if (cfg.isUseLocalLlm()) {
            displayCacheSettings(src, cfg);
        }

        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.translatable("ai.status.config_file", rt.getLoader().getConfigPath()), false);
        src.sendFeedback(() -> Text.translatable("ai.status.change_hint"), false);
        src.sendFeedback(() -> Text.translatable("ai.status.divider"), false);

        return Command.SINGLE_SUCCESS;
    }

    private static int getPendingCommandCount(ServerCommandSource source) {
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) return 0;
        List<String> cmds = getRuntime().peekPending(player.getUuidAsString());
        return cmds == null ? 0 : cmds.size();
    }

    private static void displayGenerationSettings(ServerCommandSource src, AiConfig cfg) {
        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.translatable("ai.status.section.gen"), false);

        double temp = cfg.getTemperature();
        String tempKey = temp < 0.3 ? "ai.status.temp.accurate" : temp < 0.7 ? "ai.status.temp.balanced" : "ai.status.temp.creative";
        src.sendFeedback(() -> Text.translatable("ai.status.temp",
                String.format("%.1f", temp), Text.translatable(tempKey)), false);

        int tokens = cfg.getMaxTokens();
        String tokKey = tokens < 512 ? "ai.status.tokens.small"
                : tokens < 1024 ? "ai.status.tokens.medium"
                : tokens < 2048 ? "ai.status.tokens.large"
                : "ai.status.tokens.xlarge";
        src.sendFeedback(() -> Text.translatable("ai.status.tokens", tokens, Text.translatable(tokKey)), false);
    }

    private static void displayIntelligenceFeatures(ServerCommandSource src, AiConfig cfg) {
        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.translatable("ai.status.section.intel"), false);
        src.sendFeedback(() -> Text.translatable("ai.status.cot",
                Text.translatable(cfg.isEnableChainOfThought() ? "ai.status.enabled" : "ai.status.disabled")), false);
        src.sendFeedback(() -> Text.translatable("ai.status.fewshot",
                Text.translatable(cfg.isEnableFewShot() ? "ai.status.enabled" : "ai.status.disabled")), false);
    }

    private static void displayExecutionSettings(ServerCommandSource src, AiConfig cfg, int pendingCount) {
        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.translatable("ai.status.section.exec"), false);
        src.sendFeedback(() -> Text.translatable("ai.status.auto",
                Text.translatable(cfg.isAutoExecute() ? "ai.status.auto.on" : "ai.status.auto.off")), false);
        src.sendFeedback(() -> Text.translatable("ai.status.pending", pendingCount), false);
    }

    private static void displayCacheSettings(ServerCommandSource src, AiConfig cfg) {
        src.sendFeedback(() -> Text.literal(""), false);
        src.sendFeedback(() -> Text.translatable("ai.status.section.cache"), false);
        src.sendFeedback(() -> Text.translatable("ai.status.cache_ttl", cfg.getLocalModelsCacheTtlSeconds()), false);
    }
}

