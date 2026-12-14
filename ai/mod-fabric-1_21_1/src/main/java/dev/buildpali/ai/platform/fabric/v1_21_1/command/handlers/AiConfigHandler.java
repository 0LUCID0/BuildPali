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

/** /bp ai configuration 서브커맨드 핸들러 (i18n). */
public final class AiConfigHandler {

    private AiConfigHandler() {}

    private static AiRuntime rt() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    public static int help(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        String[] keys = {
                "ai.config.help.header",
                "ai.config.help.useLocal",
                "ai.config.help.model",
                "ai.config.help.localModel",
                "ai.config.help.localModelHint",
                "ai.config.help.apiKey",
                "ai.config.help.temperature",
                "ai.config.help.maxTokens",
                "ai.config.help.autoExecute",
                "ai.config.help.chainOfThought",
                "ai.config.help.fewShot",
                "ai.config.help.localCacheTtl"
        };
        for (String k : keys) {
            src.sendFeedback(() -> Text.translatable(k), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    public static Boolean parseToggle(String raw) {
        if (raw == null) return null;
        String norm = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if ("on".equals(norm) || "true".equals(norm)) return Boolean.TRUE;
        if ("off".equals(norm) || "false".equals(norm)) return Boolean.FALSE;
        return null;
    }

    public static int setUseLocal(CommandContext<ServerCommandSource> ctx, String enabled) {
        ServerCommandSource src = ctx.getSource();
        Boolean parsed = parseToggle(enabled);
        if (parsed == null) {
            src.sendError(Text.translatable("ai.config.toggle.invalid", enabled));
            return 0;
        }
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();
        boolean useLocal = parsed;
        cfg.setUseLocalLlm(useLocal);
        r.saveConfig();
        src.sendFeedback(() -> Text.translatable(useLocal ? "ai.config.useLocal.on" : "ai.config.useLocal.off"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int setModel(CommandContext<ServerCommandSource> ctx, String modelName) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        r.getConfig().setModel(modelName);
        r.saveConfig();
        src.sendFeedback(() -> Text.translatable("ai.config.model.set", modelName), false);
        src.sendFeedback(() -> Text.translatable("ai.config.model.hint"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int setLocalModel(CommandContext<ServerCommandSource> ctx, String modelName) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        String trimmed = normalizeModelName(modelName);
        if (trimmed.isEmpty()) {
            src.sendError(Text.translatable("ai.config.localModel.empty"));
            return 0;
        }
        r.getConfig().setLocalLlmModel(trimmed);
        r.saveConfig();
        src.sendFeedback(() -> Text.translatable("ai.config.localModel.set", trimmed), false);
        src.sendFeedback(() -> Text.translatable("ai.config.localModel.pullHint", trimmed), false);
        src.sendFeedback(() -> Text.translatable("ai.config.localModel.quoteHint"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int setApiKey(CommandContext<ServerCommandSource> ctx, String apiKey) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        r.getConfig().setOpenAiApiKey(apiKey);
        r.saveConfig();
        String masked = apiKey.length() > 10 ? apiKey.substring(0, 10) + "..." : "***";
        src.sendFeedback(() -> Text.translatable("ai.config.apiKey.set", masked), false);
        src.sendFeedback(() -> Text.translatable("ai.config.apiKey.hint"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int setTemperature(CommandContext<ServerCommandSource> ctx, String tempStr) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        try {
            double temp = Double.parseDouble(tempStr);
            if (temp < 0 || temp > 1) {
                src.sendError(Text.translatable("ai.config.temp.range"));
                return 0;
            }
            r.getConfig().setTemperature(temp);
            r.saveConfig();
            src.sendFeedback(() -> Text.translatable("ai.config.temp.set", temp), false);
            return Command.SINGLE_SUCCESS;
        } catch (NumberFormatException e) {
            src.sendError(Text.translatable("ai.config.number.invalid", "0.4"));
            return 0;
        }
    }

    public static int setAutoExecute(CommandContext<ServerCommandSource> ctx, String enabled) {
        ServerCommandSource src = ctx.getSource();
        Boolean parsed = parseToggle(enabled);
        if (parsed == null) {
            src.sendError(Text.translatable("ai.config.toggle.invalid", enabled));
            return 0;
        }
        AiRuntime r = rt();
        boolean autoExec = parsed;
        r.getConfig().setAutoExecute(autoExec);
        r.saveConfig();
        src.sendFeedback(() -> Text.translatable(autoExec ? "ai.config.autoExec.on" : "ai.config.autoExec.off"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int setLocalCacheTtl(CommandContext<ServerCommandSource> ctx, String secondsStr) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        try {
            long seconds = Long.parseLong(secondsStr);
            if (seconds < 0 || seconds > 86400) {
                src.sendError(Text.translatable("ai.config.ttl.range"));
                return 0;
            }
            r.getConfig().setLocalModelsCacheTtlSeconds(seconds);
            r.saveConfig();
            src.sendFeedback(() -> Text.translatable("ai.config.ttl.set", seconds), false);
            return Command.SINGLE_SUCCESS;
        } catch (NumberFormatException e) {
            src.sendError(Text.translatable("ai.config.number.invalid", "300"));
            return 0;
        }
    }

    public static int setMaxTokens(CommandContext<ServerCommandSource> ctx, String tokensStr) {
        ServerCommandSource src = ctx.getSource();
        AiRuntime r = rt();
        try {
            int tokens = Integer.parseInt(tokensStr);
            if (tokens < 128 || tokens > 16384) {
                src.sendError(Text.translatable("ai.config.tokens.range"));
                return 0;
            }
            r.getConfig().setMaxTokens(tokens);
            r.saveConfig();
            String sizeKey;
            if (tokens <= 512) sizeKey = "ai.config.tokens.small";
            else if (tokens <= 1024) sizeKey = "ai.config.tokens.medium";
            else if (tokens <= 2048) sizeKey = "ai.config.tokens.large";
            else sizeKey = "ai.config.tokens.xlarge";
            src.sendFeedback(() -> Text.translatable("ai.config.tokens.set", tokens, Text.translatable(sizeKey)), false);
            return Command.SINGLE_SUCCESS;
        } catch (NumberFormatException e) {
            src.sendError(Text.translatable("ai.config.number.invalid", "1024"));
            return 0;
        }
    }

    public static int setChainOfThought(CommandContext<ServerCommandSource> ctx, String enabled) {
        ServerCommandSource src = ctx.getSource();
        Boolean parsed = parseToggle(enabled);
        if (parsed == null) {
            src.sendError(Text.translatable("ai.config.toggle.invalid", enabled));
            return 0;
        }
        AiRuntime r = rt();
        boolean enable = parsed;
        r.getConfig().setEnableChainOfThought(enable);
        r.saveConfig();
        src.sendFeedback(() -> Text.translatable(enable ? "ai.config.cot.on" : "ai.config.cot.off"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int setFewShot(CommandContext<ServerCommandSource> ctx, String enabled) {
        ServerCommandSource src = ctx.getSource();
        Boolean parsed = parseToggle(enabled);
        if (parsed == null) {
            src.sendError(Text.translatable("ai.config.toggle.invalid", enabled));
            return 0;
        }
        AiRuntime r = rt();
        boolean enable = parsed;
        r.getConfig().setEnableFewShot(enable);
        r.saveConfig();
        src.sendFeedback(() -> Text.translatable(enable ? "ai.config.fewshot.on" : "ai.config.fewshot.off"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static void listLocalModelsAsync(ServerCommandSource src, boolean showHeader) {
        var server = src.getServer();
        if (showHeader) {
            src.sendFeedback(() -> Text.translatable("ai.config.local.listing"), false);
        }
        CompletableFuture.runAsync(() -> {
            List<String> models = LocalModelCache.refreshLocalModelCache();
            server.execute(() -> {
                if (models.isEmpty()) {
                    src.sendFeedback(() -> Text.translatable("ai.config.local.none"), false);
                    return;
                }
                if (showHeader) {
                    src.sendFeedback(() -> Text.translatable("ai.config.local.header"), false);
                }
                for (String m : models) {
                    src.sendFeedback(() -> Text.translatable("ai.config.local.entry", m), false);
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

