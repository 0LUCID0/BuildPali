package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;
import java.util.concurrent.TimeUnit;


import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.LongSupplier;

/**
 * Ollama 로컬 모델 목록 캐시 + Brigadier suggestion 헬퍼.
 *
 * <p>{@link dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommands}에서 분리되었다.
 * TTL은 호출자가 {@link LongSupplier}로 주입한다(런타임 설정 의존성 제거).
 */
public final class LocalModelCache {

    private static volatile List<String> cachedLocalModels = List.of();
    private static volatile long cachedLocalModelsAtMs = 0L;
    private static final Object lock = new Object();
    private static volatile CompletableFuture<List<String>> ongoingRefresh = null;

    /** 호출자가 주입한 TTL 초 공급기 (음수면 0으로 취급). */
    public static volatile LongSupplier ttlSecondsSupplier = () -> 0L;

    private LocalModelCache() {}

    private static long getLocalModelCacheTtlMs() {
        long seconds = ttlSecondsSupplier.getAsLong();
        if (seconds < 0) seconds = 0;
        return seconds * 1000L;
    }

    public static boolean isLocalModelCacheStale() {
        long ttlMs = getLocalModelCacheTtlMs();
        long now = System.currentTimeMillis();
        if (ttlMs <= 0) {
            return cachedLocalModelsAtMs == 0L;
        }
        return cachedLocalModelsAtMs == 0L || now - cachedLocalModelsAtMs > ttlMs;
    }

    public static List<String> refreshLocalModelCache() {
        List<String> lines = fetchLocalModelList();
        cachedLocalModels = lines;
        cachedLocalModelsAtMs = System.currentTimeMillis();
        return lines;
    }

    public static List<String> getCached() {
        return cachedLocalModels;
    }

    public static List<String> fetchLocalModelList() {
        List<String> lines = new ArrayList<>();
        try {
            ProcessBuilder pb = new ProcessBuilder("ollama", "list");
            pb.redirectErrorStream(true);
            Process p = pb.start();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) continue;
                    lines.add(line);
                }
            }
            int code = p.waitFor();
            if (code != 0) {
                return List.of();
            }
        } catch (Exception e) {
            return List.of();
        }

        if (!lines.isEmpty() && lines.get(0).toLowerCase(Locale.ROOT).startsWith("name")) {
            lines.remove(0);
        }
        List<String> names = new ArrayList<>(lines.size());
        for (String line : lines) {
            int ws = -1;
            for (int i = 0; i < line.length(); i++) {
                if (Character.isWhitespace(line.charAt(i))) {
                    ws = i;
                    break;
                }
            }
            names.add(ws >= 0 ? line.substring(0, ws) : line);
        }
        return names;
    }

    public static CompletableFuture<List<String>> getOrTriggerRefreshAsync() {
        if (ongoingRefresh != null) {
            return ongoingRefresh;
        }
        synchronized (lock) {
            if (ongoingRefresh == null) {
                ongoingRefresh = CompletableFuture.supplyAsync(() -> {
                    try {
                        return refreshLocalModelCache();
                    } finally {
                        ongoingRefresh = null;
                    }
                });
            }
            return ongoingRefresh;
        }
    }

    public static CompletableFuture<Suggestions> suggestLocalModels(SuggestionsBuilder builder) {
        String remaining = builder.getRemaining().trim();
        List<String> cached = cachedLocalModels;
        if (isLocalModelCacheStale()) {
            if (cached.isEmpty()) {
                try {
                    cached = getOrTriggerRefreshAsync().get(5, TimeUnit.SECONDS);
                } catch (Exception e) {
                    cached = List.of();
                }
            } else {
                getOrTriggerRefreshAsync();
            }
        }
        for (String m : cached) {
            if (remaining.isEmpty() || m.startsWith(remaining)) {
                String suggestion = m.contains(":") ? "\"" + m + "\"" : m;
                builder.suggest(suggestion);
            }
        }
        return builder.buildFuture();
    }
}

