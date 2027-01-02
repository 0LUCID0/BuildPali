package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiModels;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.Locale;

/**
 * Detects cloud (OpenAI-compatible) models from the provider's {@code /v1/models} endpoint when an API key is set,
 * caches the result, and feeds Brigadier suggestions. Mirrors {@link LocalModelCache} for the local (Ollama) side.
 *
 * <p>Without a key the endpoint can't be queried, so no suggestions are offered (the argument still accepts any
 * typed value). No model names are hard-coded.</p>
 */
public final class CloudModelCache {

    private static final long TTL_MS = 300_000L;

    private static volatile List<String> cached = List.of();
    private static volatile long cachedAtMs = 0L;
    private static volatile String cachedFor = "";   // key+url the cache was fetched for; a change invalidates it
    private static final Object LOCK = new Object();
    private static volatile CompletableFuture<List<String>> ongoing = null;

    private CloudModelCache() {}

    private static String fingerprint(String apiKey, String baseUrl) {
        return (apiKey == null ? "" : apiKey) + "\u0000" + (baseUrl == null ? "" : baseUrl);
    }

    /** Blocking fetch of the provider's model ids. Returns an empty list on any failure. */
    public static List<String> fetchCloudModelList(String apiKey, String baseUrl) {
        if (apiKey == null || apiKey.isBlank()) return List.of();
        try {
            return AiModels.list(baseUrl, apiKey);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        } catch (Exception e) {
            return List.of();
        }
    }

    private static boolean isStale(String fp) {
        return cachedAtMs == 0L || !fp.equals(cachedFor) || System.currentTimeMillis() - cachedAtMs > TTL_MS;
    }

    private static CompletableFuture<List<String>> refreshAsync(String apiKey, String baseUrl, String fp) {
        if (ongoing != null) return ongoing;
        synchronized (LOCK) {
            if (ongoing == null) {
                ongoing = CompletableFuture.supplyAsync(() -> {
                    try {
                        List<String> list = fetchCloudModelList(apiKey, baseUrl);
                        if (!list.isEmpty()) {
                            cached = list;
                            cachedAtMs = System.currentTimeMillis();
                            cachedFor = fp;
                        }
                        return list;
                    } finally {
                        ongoing = null;
                    }
                });
            }
            return ongoing;
        }
    }

    /**
     * Suggests detected cloud models when {@code apiKey} is set; otherwise offers nothing (no hard-coded names).
     * Safe to call from a Brigadier suggestion callback (blocks briefly only on a cold cache).
     */
    public static CompletableFuture<Suggestions> suggestCloudModels(SuggestionsBuilder builder, String apiKey, String baseUrl) {
        if (apiKey == null || apiKey.isBlank()) {
            return builder.buildFuture();   // no key → can't list the endpoint; suggest nothing rather than stale names
        }
        String remaining = builder.getRemaining().trim();
        String fp = fingerprint(apiKey, baseUrl);
        List<String> models = cached;
        if (isStale(fp)) {
            if (models.isEmpty() || !fp.equals(cachedFor)) {
                try {
                    models = refreshAsync(apiKey, baseUrl, fp).get(5, TimeUnit.SECONDS);
                } catch (Exception e) {
                    models = cached;
                }
            } else {
                refreshAsync(apiKey, baseUrl, fp);
            }
        }
        String lower = remaining.toLowerCase(Locale.ROOT);
        for (String m : models) {
            if (remaining.isEmpty() || m.toLowerCase(Locale.ROOT).startsWith(lower)) {
                builder.suggest(m);
            }
        }
        return builder.buildFuture();
    }
}
