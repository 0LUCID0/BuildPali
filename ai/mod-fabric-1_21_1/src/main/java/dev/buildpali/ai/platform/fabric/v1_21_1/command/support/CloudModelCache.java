package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Detects cloud (OpenAI-compatible) models from the provider's {@code /v1/models} endpoint when an API key is set,
 * caches the result, and feeds Brigadier suggestions. Mirrors {@link LocalModelCache} for the local (Ollama) side.
 *
 * <p>When no key is configured it falls back to a small static list of well-known model ids, since the endpoint
 * cannot be queried without credentials.</p>
 */
public final class CloudModelCache {

    /** Shown when no API key is set (the endpoint can't be listed without one). */
    private static final List<String> FALLBACK = List.of(
            "gpt-4o", "gpt-4o-mini", "o1-preview", "o1-mini", "gpt-4-turbo",
            "claude-3-5-sonnet-latest", "claude-3-5-haiku-latest");

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private static final long TTL_MS = 300_000L;

    private static volatile List<String> cached = List.of();
    private static volatile long cachedAtMs = 0L;
    private static volatile String cachedFor = "";   // key+url the cache was fetched for; a change invalidates it
    private static final Object LOCK = new Object();
    private static volatile CompletableFuture<List<String>> ongoing = null;

    private CloudModelCache() {}

    /** Derives the models-list URL from a chat-completions base URL (OpenAI-compatible). */
    public static String modelsUrlFrom(String baseUrl) {
        String u = baseUrl == null ? "" : baseUrl.trim();
        if (u.isEmpty()) return "https://api.openai.com/v1/models";
        int idx = u.indexOf("/chat/completions");
        if (idx >= 0) return u.substring(0, idx) + "/models";
        if (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        if (u.endsWith("/models")) return u;
        return u + "/models";
    }

    private static String fingerprint(String apiKey, String baseUrl) {
        return (apiKey == null ? "" : apiKey) + "\u0000" + (baseUrl == null ? "" : baseUrl);
    }

    /** Blocking fetch of the provider's model ids. Returns an empty list on any failure. */
    public static List<String> fetchCloudModelList(String apiKey, String baseUrl) {
        if (apiKey == null || apiKey.isBlank()) return List.of();
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(modelsUrlFrom(baseUrl)))
                    .timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> res = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 != 2) return List.of();
            JsonObject root = JsonParser.parseString(res.body()).getAsJsonObject();
            JsonArray data = root.has("data") && root.get("data").isJsonArray() ? root.getAsJsonArray("data") : null;
            if (data == null) return List.of();
            List<String> ids = new ArrayList<>(data.size());
            for (var el : data) {
                if (!el.isJsonObject()) continue;
                JsonObject o = el.getAsJsonObject();
                if (o.has("id") && o.get("id").isJsonPrimitive()) {
                    String id = o.get("id").getAsString().trim();
                    if (!id.isEmpty()) ids.add(id);
                }
            }
            ids.sort(String.CASE_INSENSITIVE_ORDER);
            return ids;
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
     * Suggests detected cloud models when {@code apiKey} is set; otherwise the static fallback list.
     * Safe to call from a Brigadier suggestion callback (blocks briefly only on a cold cache).
     */
    public static CompletableFuture<Suggestions> suggestCloudModels(SuggestionsBuilder builder, String apiKey, String baseUrl) {
        String remaining = builder.getRemaining().trim();
        List<String> models;
        if (apiKey == null || apiKey.isBlank()) {
            models = FALLBACK;
        } else {
            String fp = fingerprint(apiKey, baseUrl);
            models = cached;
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
            if (models.isEmpty()) models = FALLBACK;   // key present but endpoint unreachable
        }
        for (String m : models) {
            if (remaining.isEmpty() || m.toLowerCase(java.util.Locale.ROOT).startsWith(remaining.toLowerCase(java.util.Locale.ROOT))) {
                builder.suggest(m);
            }
        }
        return builder.buildFuture();
    }
}
