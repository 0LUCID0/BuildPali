package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.CommandAutoCompleteHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorBackendSyncManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * 실시간 LLM 모델 목록 비동기 탐색기 (AiModelDiscoveryClient).
 *
 * <p>하드코딩된 모델 프리셋 없이, (1) 서버의 {@code /bp ai configuration model|localModel} Brigadier 자동완성 제안
 * (CloudModelCache / LocalModelCache)과 (2) 로컬 Ollama({@code /api/tags})·OpenAI 호환 엔드포인트({@code /models})를
 * 비동기로 조회해 UI에 실제 사용 가능한 모델 목록을 제공합니다.</p>
 */
public final class AiModelDiscoveryClient {

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();
    private static final long CACHE_TTL_MS = 60_000L;

    private static volatile List<String> cachedModels = List.of();
    private static volatile String cachedFingerprint = "";
    private static volatile long cachedAtMs = 0L;
    private static volatile boolean loading = false;

    private AiModelDiscoveryClient() {}

    /**
     * A model name without the quotes a command argument puts round it: {@code "qwen3.5:9b"} is {@code qwen3.5:9b}
     * (sent with the quotes, Ollama finds no such model). Names without quotes come back trimmed.
     */
    public static String unquote(String name) {
        if (name == null) return null;
        String s = name.trim();
        if (s.length() >= 2 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"') {
            s = s.substring(1, s.length() - 1).replace("\\\"", "\"").replace("\\\\", "\\");
        }
        return s;
    }

    public static List<String> getCachedModels(EditorState state) {
        String fp = fingerprint(state);
        return fp.equals(cachedFingerprint) ? cachedModels : List.of();
    }

    public static boolean isLoading(EditorState state) {
        return loading && fingerprint(state).equals(cachedFingerprint);
    }

    public static void ensureFresh(EditorState state, Runnable onUpdated) {
        String fp = fingerprint(state);
        boolean stale = !fp.equals(cachedFingerprint)
                || cachedAtMs == 0L
                || System.currentTimeMillis() - cachedAtMs > CACHE_TTL_MS;
        if (stale && !loading) {
            refresh(state, onUpdated);
        }
    }

    public static void refresh(EditorState state, Runnable onUpdated) {
        if (state == null) return;
        final String fp = fingerprint(state);
        final boolean isLocal = state.useLocalLlm || state.selectedAiModel == 3;
        final String localUrl = state.localLlmUrl;
        final String cloudBase = state.aiBaseUrl;
        final String apiKey = state.aiApiKey;

        cachedFingerprint = fp;
        if (!fp.equals(cachedFingerprint)) {
            cachedModels = List.of();
        }
        loading = true;

        String cmdPrefix = isLocal ? "/bp ai configuration localmodel " : "/bp ai configuration model ";
        CompletableFuture<List<String>> brigadierFuture = CommandAutoCompleteHelper
                .getSuggestions(cmdPrefix, cmdPrefix.length())
                .thenApply(items -> {
                    List<String> out = new ArrayList<>(items.size());
                    for (var item : items) {
                        if (item.insertText != null && !item.insertText.isBlank()) {
                            // the command quotes names with ':' ("qwen3.5:9b"); the model's name is without them
                            out.add(unquote(item.insertText));
                        }
                    }
                    return out;
                })
                .exceptionally(ex -> Collections.emptyList());

        CompletableFuture<List<String>> httpFuture = CompletableFuture.supplyAsync(() ->
                isLocal ? probeLocalModels(localUrl) : probeCloudModels(apiKey, cloudBase));

        CompletableFuture.allOf(brigadierFuture, httpFuture).whenComplete((ignored, err) -> {
            Set<String> merged = new LinkedHashSet<>();
            merged.addAll(brigadierFuture.getNow(Collections.emptyList()));
            merged.addAll(httpFuture.getNow(Collections.emptyList()));

            if (fp.equals(cachedFingerprint)) {
                cachedModels = List.copyOf(merged);
                cachedAtMs = System.currentTimeMillis();
                loading = false;
            }
            if (onUpdated != null) {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (mc != null) {
                    mc.execute(onUpdated);
                } else {
                    onUpdated.run();
                }
            }
        });
    }

    private static String fingerprint(EditorState state) {
        if (state == null) return "";
        boolean local = state.useLocalLlm || state.selectedAiModel == 3;
        return local + "|" + safe(state.localLlmUrl) + "|" + safe(state.aiBaseUrl)
                + "|" + Integer.toHexString(safe(state.aiApiKey).hashCode());
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private static List<String> probeLocalModels(String rawUrl) {
        String endpoint = EditorBackendSyncManager.localEndpoint(rawUrl);
        try {
            URI uri = URI.create(endpoint);
            String origin = uri.getScheme() + "://" + uri.getAuthority();
            if (endpoint.contains("/v1/")) {
                return fetchOpenAiStyleModels(origin + "/v1/models", null, false);
            }
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(origin + "/api/tags"))
                    .timeout(Duration.ofSeconds(4))
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 != 2) return List.of();
            JsonObject root = JsonParser.parseString(res.body()).getAsJsonObject();
            JsonArray arr = root.has("models") && root.get("models").isJsonArray()
                    ? root.getAsJsonArray("models") : null;
            if (arr == null) return List.of();
            List<String> out = new ArrayList<>(arr.size());
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) continue;
                JsonObject o = el.getAsJsonObject();
                if (o.has("name") && o.get("name").isJsonPrimitive()) {
                    String name = o.get("name").getAsString().trim();
                    if (!name.isEmpty()) out.add(name);
                }
            }
            return out;
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private static List<String> probeCloudModels(String apiKey, String baseUrl) {
        if (apiKey == null || apiKey.isBlank()) return List.of();
        String u = baseUrl == null ? "" : baseUrl.trim();
        if (u.isEmpty()) return List.of();
        String modelsUrl;
        int chatIdx = u.indexOf("/chat/completions");
        if (chatIdx >= 0) {
            modelsUrl = u.substring(0, chatIdx) + "/models";
        } else if (u.endsWith("/models")) {
            modelsUrl = u;
        } else {
            modelsUrl = (u.endsWith("/") ? u.substring(0, u.length() - 1) : u) + "/models";
        }
        boolean isAnthropic = modelsUrl.contains("anthropic.com");
        return fetchOpenAiStyleModels(modelsUrl, apiKey.trim(), isAnthropic);
    }

    private static List<String> fetchOpenAiStyleModels(String modelsUrl, String apiKey, boolean isAnthropic) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(modelsUrl))
                    .timeout(Duration.ofSeconds(4))
                    .header("Accept", "application/json")
                    .GET();
            if (apiKey != null && !apiKey.isBlank()) {
                if (isAnthropic) {
                    builder.header("x-api-key", apiKey);
                    builder.header("anthropic-version", "2023-06-01");
                } else {
                    builder.header("Authorization", "Bearer " + apiKey);
                }
            }
            HttpResponse<String> res = HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 != 2) return List.of();
            JsonObject root = JsonParser.parseString(res.body()).getAsJsonObject();
            JsonArray arr = root.has("data") && root.get("data").isJsonArray()
                    ? root.getAsJsonArray("data") : null;
            if (arr == null) return List.of();
            List<String> out = new ArrayList<>(arr.size());
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) continue;
                JsonObject o = el.getAsJsonObject();
                if (o.has("id") && o.get("id").isJsonPrimitive()) {
                    String id = o.get("id").getAsString().trim();
                    if (!id.isEmpty()) out.add(id);
                }
            }
            return out;
        } catch (Exception ignored) {
            return List.of();
        }
    }
}
