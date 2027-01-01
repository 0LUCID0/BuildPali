package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.BuildModule;
import dev.buildpali.ai.logic.pipeline.ModuleRegistry;
import dev.buildpali.ai.logic.pipeline.PromptLoader;
import net.minecraft.server.command.ServerCommandSource;

import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Command handlers for inspecting, listing, and reloading AI prompt overrides.
 */
public final class PromptsSubCommandHandler {

    private static final Pattern NEWLINE_PATTERN = Pattern.compile("\\r?\\n");

    private PromptsSubCommandHandler() {}

    public static void sendPromptsHelp(ServerCommandSource src) {
        src.sendFeedback(() -> LocalizationService.translated("ai.prompts.usage.header"), false);
        src.sendFeedback(() -> LocalizationService.translated("ai.prompts.usage.list"), false);
        src.sendFeedback(() -> LocalizationService.translated("ai.prompts.usage.reload"), false);
        src.sendFeedback(() -> LocalizationService.translated("ai.prompts.usage.show"), false);
        src.sendFeedback(() -> LocalizationService.translated("ai.prompts.usage.reset"), false);
        Path dir = PromptLoader.getOverrideDir();
        src.sendFeedback(() -> LocalizationService.translated("ai.prompts.usage.folder", dir == null ? LocalizationService.translated("ai.common.unset").getString() : dir.toString()), false);
    }

    public static int executePromptsList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        List<String> ids = PromptLoader.listOverrides();
        Path dir = PromptLoader.getOverrideDir();
        src.sendFeedback(() -> LocalizationService.translated("ai.prompts.folder_header", dir == null ? LocalizationService.translated("ai.common.unset").getString() : dir.toString()), false);
        if (ids.isEmpty()) {
            src.sendFeedback(() -> LocalizationService.translated("ai.prompts.no_files"), false);
        } else {
            for (String id : ids) {
                src.sendFeedback(() -> LocalizationService.translated("ai.prompts.file_entry", id), false);
            }
        }
        return Command.SINGLE_SUCCESS;
    }

    public static int executePromptsReload(CommandContext<ServerCommandSource> ctx) {
        PromptLoader.reload();
        ctx.getSource().sendFeedback(() -> LocalizationService.translated("ai.prompts.cache_cleared"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executePromptsShow(CommandContext<ServerCommandSource> ctx, String id) {
        ServerCommandSource src = ctx.getSource();
        BuildModule m = ModuleRegistry.get(id);
        if (m == null) {
            src.sendError(LocalizationService.translated("ai.prompts.unknown_module", id));
            return 0;
        }
        // 빈 컨텍스트로 시스템 프롬프트만 조회
        String text = m.buildSystemPrompt(BuildContext.builder().build());
        src.sendFeedback(() -> LocalizationService.translated("ai.prompts.module_prompt_header", id, text.length()), false);
        for (String line : NEWLINE_PATTERN.split(text)) {
            src.sendFeedback(() -> LocalizationService.translated("ai.prompts.prompt_line", line), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    public static int executePromptsReset(CommandContext<ServerCommandSource> ctx, String id) {
        PromptLoader.overridePrompt(id, null);
        ctx.getSource().sendFeedback(() -> LocalizationService.translated("ai.prompts.override_cleared", id), false);
        return Command.SINGLE_SUCCESS;
    }
}
