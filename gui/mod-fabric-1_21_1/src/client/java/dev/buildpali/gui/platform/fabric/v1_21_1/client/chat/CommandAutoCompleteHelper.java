package dev.buildpali.gui.platform.fabric.v1_21_1.client.chat;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.command.CommandSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 플레이어 권한 기반 실시간 명령어 및 수신자 자동완성 헬퍼 (CommandAutoCompleteHelper)
 */
public final class CommandAutoCompleteHelper {

    private CommandAutoCompleteHelper() {}

    public static class SuggestionItem {
        public final String insertText;
        public final String displayText;
        public final String tooltip;
        public final int start;
        public final int end;

        public SuggestionItem(String insertText, String displayText, String tooltip, int start, int end) {
            this.insertText = insertText;
            this.displayText = displayText;
            this.tooltip = tooltip;
            this.start = start;
            this.end = end;
        }
    }

    /**
     * 현재 입력값과 커서 위치를 바탕으로 적절한 자동완성 제안 목록을 비동기로 조회합니다.
     */
    public static CompletableFuture<List<SuggestionItem>> getSuggestions(String input, int cursor) {
        if (input == null) {
            return CompletableFuture.completedFuture(Collections.emptyList());
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) {
            return CompletableFuture.completedFuture(Collections.emptyList());
        }

        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        if (handler == null) {
            return CompletableFuture.completedFuture(Collections.emptyList());
        }

        // 1. '/' 로 시작하는 명령어 자동완성 (현재 플레이어 권한 기반)
        if (input.startsWith("/")) {
            CommandDispatcher<CommandSource> dispatcher = handler.getCommandDispatcher();
            CommandSource source = handler.getCommandSource();
            if (dispatcher == null || source == null) {
                return CompletableFuture.completedFuture(Collections.emptyList());
            }

            String cmdText = input.substring(1);
            int brigadierCursor = Math.max(0, cursor - 1);
            if (brigadierCursor > cmdText.length()) {
                brigadierCursor = cmdText.length();
            }

            try {
                ParseResults<CommandSource> parseResults = dispatcher.parse(cmdText, source);
                return dispatcher.getCompletionSuggestions(parseResults, brigadierCursor)
                        .thenApply(suggestions -> {
                            List<SuggestionItem> items = new ArrayList<>();
                            for (Suggestion s : suggestions.getList()) {
                                String text = s.getText();
                                String tooltip = s.getTooltip() != null ? s.getTooltip().getString() : null;
                                // '/' 오프셋 +1 반영
                                int start = s.getRange().getStart() + 1;
                                int end = s.getRange().getEnd() + 1;
                                items.add(new SuggestionItem(text, "/" + text, tooltip, start, end));
                            }
                            return items;
                        }).exceptionally(ex -> Collections.emptyList());
            } catch (Exception e) {
                return CompletableFuture.completedFuture(Collections.emptyList());
            }
        }

        // 2. '@' 로 시작하는 멘션 / 대상자 자동완성 (@ai, @all, 플레이어 목록)
        if (input.contains("@")) {
            int atIndex = input.lastIndexOf('@', Math.max(0, cursor - 1));
            if (atIndex != -1) {
                String prefix = input.substring(atIndex + 1, cursor).toLowerCase();
                List<SuggestionItem> items = new ArrayList<>();

                // AI 코파일럿
                if ("ai".startsWith(prefix)) {
                    items.add(new SuggestionItem("@ai ", "@ai", "AI Copilot Prompt", atIndex, cursor));
                }
                // 전체 공지/채팅
                if ("all".startsWith(prefix)) {
                    items.add(new SuggestionItem("@all ", "@all", "Global Server Broadcast", atIndex, cursor));
                }

                // 현재 접속 중인 플레이어 목록
                for (PlayerListEntry entry : handler.getPlayerList()) {
                    if (entry.getProfile() != null && entry.getProfile().getName() != null) {
                        String name = entry.getProfile().getName();
                        if (name.toLowerCase().startsWith(prefix)) {
                            items.add(new SuggestionItem("@" + name + " ", "@" + name, "Player", atIndex, cursor));
                        }
                    }
                }
                return CompletableFuture.completedFuture(items);
            }
        }

        return CompletableFuture.completedFuture(Collections.emptyList());
    }
}
