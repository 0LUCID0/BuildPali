package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiErrorText;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;

import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiCommandHistory;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;

import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.List;

/** /bp ai history 서브커맨드 핸들러 (i18n). */
public final class AiHistoryHandler {

    private AiHistoryHandler() {}

    private static AiRuntime rt() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    public static int undo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player != null) {
            AiCommandHistory.BuildSessionRecord buildRecord = rt().getHistory().popBuildSession(player.getUuidAsString());
            if (buildRecord != null && !buildRecord.commands.isEmpty()) {
                ctx.getSource().sendFeedback(() -> Text.translatable("ai.history.undo_build", buildRecord.prompt, buildRecord.commands.size()), false);
                ctx.getSource().getServer().getCommandManager().executeWithPrefix(ctx.getSource(), "/bp history rollback job");
                return Command.SINGLE_SUCCESS;
            }
        }
        return undoMultiple(ctx, 1);
    }

    public static int undoMultiple(CommandContext<ServerCommandSource> ctx, int count) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        if (count < 1 || count > 50) {
            source.sendError(Text.translatable("ai.history.count_range"));
            return 0;
        }

        AiRuntime r = rt();
        String playerId = player.getUuidAsString();

        source.sendFeedback(() -> Text.translatable("ai.history.undo_progress", count), false);

        int undoneCount = 0;
        for (int i = 0; i < count; i++) {
            AiCommandHistory.HistoryEntry entry = r.undoAiCommand(playerId);
            if (entry == null) {
                if (i == 0) {
                    source.sendFeedback(() -> Text.translatable("ai.history.undo_none"), false);
                } else {
                    final int done = i;
                    source.sendFeedback(() -> Text.translatable("ai.history.undo_partial", done), false);
                }
                return undoneCount;
            }
            final int stepNum = i + 1;
            final String cmdDesc = entry.toString();
            source.sendFeedback(() -> Text.translatable("ai.history.undo_entry", stepNum, count, cmdDesc), false);

            try {
                source.getServer().getCommandManager().executeWithPrefix(source, "/bp history undo");
                undoneCount++;
                Thread.sleep(200);
            } catch (Exception e) {
                source.sendFeedback(() -> Text.translatable("ai.history.undo_error", AiErrorText.of(e)), false);
            }
        }

        final int finalCount = undoneCount;
        source.sendFeedback(() -> Text.translatable("ai.history.undo_done", finalCount), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int rollback(CommandContext<ServerCommandSource> ctx) {
        return rollbackWithTag(ctx, null);
    }

    public static int rollbackWithTag(CommandContext<ServerCommandSource> ctx, String tag) {
        ServerCommandSource source = ctx.getSource();
        String cmd = (tag != null && !tag.isBlank()) ? "/bp history rollback job " + tag : "/bp history rollback job";
        source.getServer().getCommandManager().executeWithPrefix(source, cmd);
        return Command.SINGLE_SUCCESS;
    }

    public static int redo(CommandContext<ServerCommandSource> ctx) {
        return redoMultiple(ctx, 1);
    }

    public static int redoMultiple(CommandContext<ServerCommandSource> ctx, int count) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        if (count < 1 || count > 50) {
            source.sendError(Text.translatable("ai.history.count_range"));
            return 0;
        }

        AiRuntime r = rt();
        String playerId = player.getUuidAsString();

        source.sendFeedback(() -> Text.translatable("ai.history.redo_progress", count), false);

        int redoneCount = 0;
        for (int i = 0; i < count; i++) {
            AiCommandHistory.HistoryEntry entry = r.redoAiCommand(playerId);
            if (entry == null) {
                if (i == 0) {
                    source.sendFeedback(() -> Text.translatable("ai.history.redo_none"), false);
                } else {
                    final int done = i;
                    source.sendFeedback(() -> Text.translatable("ai.history.redo_partial", done), false);
                }
                return redoneCount;
            }
            final int stepNum = i + 1;
            final String cmdDesc = entry.toString();
            source.sendFeedback(() -> Text.translatable("ai.history.redo_entry", stepNum, count, cmdDesc), false);

            try {
                source.getServer().getCommandManager().executeWithPrefix(source, "/bp history redo");
                redoneCount++;
                Thread.sleep(200);
            } catch (Exception e) {
                source.sendFeedback(() -> Text.translatable("ai.history.redo_error", AiErrorText.of(e)), false);
            }
        }

        final int finalCount = redoneCount;
        source.sendFeedback(() -> Text.translatable("ai.history.redo_done", finalCount), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int list(CommandContext<ServerCommandSource> ctx) {
        return list(ctx, 10);
    }

    public static int list(CommandContext<ServerCommandSource> ctx, int limit) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        AiRuntime r = rt();
        String playerId = player.getUuidAsString();

        source.sendFeedback(() -> Text.translatable("ai.history.list_header"), false);
        source.sendFeedback(() -> Text.translatable("ai.history.list_stats", r.getAiHistoryStats(playerId)), false);

        List<AiCommandHistory.HistoryEntry> entries = r.getAiCommandHistory(playerId, limit);
        if (entries.isEmpty()) {
            source.sendFeedback(() -> Text.translatable("ai.history.list_empty"), false);
            return 0;
        }

        int index = 1;
        for (AiCommandHistory.HistoryEntry entry : entries) {
            final int idx = index++;
            source.sendFeedback(() -> Text.translatable("ai.history.list_entry", idx, entry.toString()), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    public static int clear(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        rt().clearAiCommandHistory(player.getUuidAsString());
        source.sendFeedback(() -> Text.translatable("ai.history.cleared"), false);
        return Command.SINGLE_SUCCESS;
    }
}

