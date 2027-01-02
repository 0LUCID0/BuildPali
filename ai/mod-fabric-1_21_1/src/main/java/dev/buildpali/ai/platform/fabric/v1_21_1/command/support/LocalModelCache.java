package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;
import java.util.concurrent.TimeUnit;


import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiModels;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Keeps the local AI server's model list (Ollama, LM Studio) for a while and offers it as command suggestions.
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

    /** The configured address of the local server. */
    public static volatile Supplier<String> urlSupplier = () -> "";
    private static volatile String cachedFor = "";   // the address the list came from; another one makes it stale

    private LocalModelCache() {}

    /** Whether the last list had {@code model}; false also when there is no list. */
    public static boolean isListed(String model) {
        return cachedFor.equals(urlSupplier.get()) && cachedLocalModels.contains(model);
    }

    private static long getLocalModelCacheTtlMs() {
        long seconds = ttlSecondsSupplier.getAsLong();
        if (seconds < 0) seconds = 0;
        return seconds * 1000L;
    }

    public static boolean isLocalModelCacheStale() {
        if (!cachedFor.equals(urlSupplier.get())) return true;
        long ttlMs = getLocalModelCacheTtlMs();
        long now = System.currentTimeMillis();
        if (ttlMs <= 0) {
            return cachedLocalModelsAtMs == 0L;
        }
        return cachedLocalModelsAtMs == 0L || now - cachedLocalModelsAtMs > ttlMs;
    }

    public static List<String> refreshLocalModelCache() {
        String url = urlSupplier.get();
        List<String> lines = fetchLocalModelList();
        cachedLocalModels = lines;
        cachedFor = url;
        cachedLocalModelsAtMs = System.currentTimeMillis();
        return lines;
    }

    /** Blocking: the models of the server at the configured address; none when it does not answer. */
    public static List<String> fetchLocalModelList() {
        try {
            return AiModels.list(urlSupplier.get(), null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        } catch (Exception e) {
            return List.of();
        }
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
            if (cached.isEmpty() || !cachedFor.equals(urlSupplier.get())) {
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
                builder.suggest(m);
            }
        }
        return builder.buildFuture();
    }
}

