package dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.registry.Registries;

import java.util.concurrent.CompletableFuture;
import net.minecraft.util.Identifier;
import java.util.Locale;

/**
 * 명령어 자동완성 제공자 - 모든 블록 (vanilla & modded) 지원
 */
public class BlockSuggestionProvider {

    /**
     * 사용 가능한 모든 블록 이름 자동완성 (네임스페이스 포함)
     *
     * 예:
     * - minecraft:stone
     * - minecraft:diamond_block
     * - modname:custom_block
     */
    public static CompletableFuture<Suggestions> suggestBlocks(
            CommandContext<ServerCommandSource> context,
            SuggestionsBuilder builder) {

        return suggestBlocks(context.getSource(), builder);
    }

    public static CompletableFuture<Suggestions> suggestBlocks(
            ServerCommandSource source,
            SuggestionsBuilder builder) {

        String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);
        boolean hasColon = remaining.indexOf(':') != -1;

        // 모든 블록 레지스트리에서 블록 이름 가져오기 (전체 ID 포함)
        Registries.BLOCK.forEach(block -> {
            Identifier id = Registries.BLOCK.getId(block);
            String fullBlockId = id.toString();  // "minecraft:stone" 형식

            // 전체 ID로 시작하는 블록 제안
            if (fullBlockId.startsWith(remaining)) {
                builder.suggest(fullBlockId);
            }
            // 또는 경로(접두사 없음)로만 시작하는 경우도 제안 (바닐라 및 모드 블록 모두 지원)
            else if (!hasColon) {
                String blockPath = id.getPath();     // "stone", "fir_log" 등
                if (blockPath.startsWith(remaining)) {
                    builder.suggest(blockPath);
                }
            }
        });

        return builder.buildFuture();
    }
}
