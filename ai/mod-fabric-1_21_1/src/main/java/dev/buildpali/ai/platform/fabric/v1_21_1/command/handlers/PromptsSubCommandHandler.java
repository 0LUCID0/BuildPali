package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.BuildModule;
import dev.buildpali.ai.logic.pipeline.ModuleRegistry;
import dev.buildpali.ai.logic.pipeline.PromptLoader;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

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
        src.sendFeedback(() -> Text.translatable("ai.prompts.usage.header"), false);
        src.sendFeedback(() -> Text.translatable("ai.prompts.usage.list"), false);
        src.sendFeedback(() -> Text.translatable("ai.prompts.usage.reload"), false);
        src.sendFeedback(() -> Text.translatable("ai.prompts.usage.show"), false);
        src.sendFeedback(() -> Text.translatable("ai.prompts.usage.reset"), false);
        Path dir = PromptLoader.getOverrideDir();
        src.sendFeedback(() -> Text.translatable("ai.prompts.usage.folder", dir == null ? Text.translatable("ai.common.unset").getString() : dir.toString()), false);
    }

    public static int executePromptsList(CommandContext<ServerCommandSource> ctx) {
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

    public static int executePromptsReload(CommandContext<ServerCommandSource> ctx) {
        PromptLoader.reload();
        ctx.getSource().sendFeedback(() -> Text.translatable("ai.prompts.cache_cleared"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executePromptsShow(CommandContext<ServerCommandSource> ctx, String id) {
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

    public static int executePromptsReset(CommandContext<ServerCommandSource> ctx, String id) {
        PromptLoader.overridePrompt(id, null);
        ctx.getSource().sendFeedback(() -> Text.translatable("ai.prompts.override_cleared", id), false);
        return Command.SINGLE_SUCCESS;
    }
}
