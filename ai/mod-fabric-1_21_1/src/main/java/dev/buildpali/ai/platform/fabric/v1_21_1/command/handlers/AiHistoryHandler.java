package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;

import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiCommandHistory;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;

import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.List;

/**
 * /bp ai history 서브커맨드 핸들러.
 * <p>이전에 {@code AiCommands}에 인라인되어 있던 6개 함수를 이전했다.
 */
public final class AiHistoryHandler {

    private AiHistoryHandler() {}

    private static AiRuntime rt() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    public static int undo(CommandContext<ServerCommandSource> ctx) {
        return undoMultiple(ctx, 1);
    }

    public static int undoMultiple(CommandContext<ServerCommandSource> ctx, int count) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        if (count < 1 || count > 50) {
            source.sendError(Text.literal("[AI] 횟수는 1~50 사이여야 합니다."));
            return 0;
        }

        AiRuntime r = rt();
        String playerId = player.getUuidAsString();

        source.sendFeedback(() -> Text.literal("§e[AI] " + count + "단계 되돌리는 중..."), false);

        int undoneCount = 0;
        for (int i = 0; i < count; i++) {
            AiCommandHistory.HistoryEntry entry = r.undoAiCommand(playerId);
            if (entry == null) {
                if (i == 0) {
                    source.sendFeedback(() -> Text.literal("[AI] 되돌릴 AI 명령어가 없습니다."), false);
                } else {
                    final int done = i;
                    source.sendFeedback(() -> Text.literal("§a[AI] " + done + "단계 되돌렸습니다. (더 이상 기록이 없음)"), false);
                }
                return undoneCount;
            }
            final int stepNum = i + 1;
            final String cmdDesc = entry.toString();
            source.sendFeedback(() -> Text.literal("§7[AI] " + stepNum + "/" + count + ": " + cmdDesc), false);

            try {
                source.getServer().getCommandManager().executeWithPrefix(source, "/bp history undo");
                undoneCount++;
                Thread.sleep(200);
            } catch (Exception e) {
                source.sendFeedback(() -> Text.literal("§c[AI] ⚠️ 되돌리기 중 오류: " + e.getMessage()), false);
            }
        }

        final int finalCount = undoneCount;
        source.sendFeedback(() -> Text.literal("§a[AI] ✓ " + finalCount + "단계 되돌렸습니다!"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int redo(CommandContext<ServerCommandSource> ctx) {
        return redoMultiple(ctx, 1);
    }

    public static int redoMultiple(CommandContext<ServerCommandSource> ctx, int count) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        if (count < 1 || count > 50) {
            source.sendError(Text.literal("[AI] 횟수는 1~50 사이여야 합니다."));
            return 0;
        }

        AiRuntime r = rt();
        String playerId = player.getUuidAsString();

        source.sendFeedback(() -> Text.literal("§e[AI] " + count + "단계 다시 실행 중..."), false);

        int redoneCount = 0;
        for (int i = 0; i < count; i++) {
            AiCommandHistory.HistoryEntry entry = r.redoAiCommand(playerId);
            if (entry == null) {
                if (i == 0) {
                    source.sendFeedback(() -> Text.literal("[AI] 다시 실행할 AI 명령어가 없습니다."), false);
                } else {
                    final int done = i;
                    source.sendFeedback(() -> Text.literal("§a[AI] " + done + "단계 다시 실행했습니다. (더 이상 기록이 없음)"), false);
                }
                return redoneCount;
            }
            final int stepNum = i + 1;
            final String cmdDesc = entry.toString();
            source.sendFeedback(() -> Text.literal("§7[AI] " + stepNum + "/" + count + ": " + cmdDesc), false);

            try {
                source.getServer().getCommandManager().executeWithPrefix(source, "/bp history redo");
                redoneCount++;
                Thread.sleep(200);
            } catch (Exception e) {
                source.sendFeedback(() -> Text.literal("§c[AI] ⚠️ 다시 실행 중 오류: " + e.getMessage()), false);
            }
        }

        final int finalCount = redoneCount;
        source.sendFeedback(() -> Text.literal("§a[AI] ✓ " + finalCount + "단계 다시 실행했습니다!"), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int list(CommandContext<ServerCommandSource> ctx, int limit) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        AiRuntime r = rt();
        String playerId = player.getUuidAsString();

        source.sendFeedback(() -> Text.literal("[AI] 명령어 히스토리:"), false);
        source.sendFeedback(() -> Text.literal("[AI] " + r.getAiHistoryStats(playerId)), false);

        List<AiCommandHistory.HistoryEntry> entries = r.getAiCommandHistory(playerId, limit);
        if (entries.isEmpty()) {
            source.sendFeedback(() -> Text.literal("[AI] 히스토리가 비어있습니다."), false);
            return 0;
        }

        int index = 1;
        for (AiCommandHistory.HistoryEntry entry : entries) {
            final int idx = index++;
            source.sendFeedback(() -> Text.literal(String.format("[AI] %d. %s", idx, entry)), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    public static int clear(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("[AI] Players only."));
            return 0;
        }
        rt().clearAiCommandHistory(player.getUuidAsString());
        source.sendFeedback(() -> Text.literal("[AI] 명령어 히스토리가 초기화되었습니다."), false);
        return Command.SINGLE_SUCCESS;
    }
}

