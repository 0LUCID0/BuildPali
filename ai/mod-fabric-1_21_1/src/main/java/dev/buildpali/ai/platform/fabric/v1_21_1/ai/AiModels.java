package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Asks the AI server which models it has and decides which one a request goes to, so that no model name is built in
 * (names go out of date within months).
 */
public final class AiModels {

    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private AiModels() {}

    /** The model {@code config} asks for; with none chosen, the local server's only model. Blocks on the network then. */
    public static String forRequest(AiConfig config) throws IOException, InterruptedException {
        boolean local = config.isUseLocalLlm();
        String chosen = local ? config.getLocalLlmModel() : config.getModel();
        boolean ask = local && (chosen == null || chosen.isBlank());
        return pick(chosen, local, ask ? list(config.getLocalLlmUrl(), null) : List.of());
    }

    static String pick(String chosen, boolean local, List<String> installed) {
        if (chosen != null && !chosen.isBlank()) return chosen;
        if (local && installed.size() == 1) return installed.get(0);
        throw new AiModelMissingException(local, installed);
    }

    /** The model names the server behind a chat address offers (Ollama, LM Studio and the cloud answer the same request). */
    public static List<String> list(String chatUrl, String apiKey) throws IOException, InterruptedException {
        HttpRequest.Builder req = HttpRequest.newBuilder()
                .uri(URI.create(listUrl(chatUrl)))
                .timeout(Duration.ofSeconds(8))
                .header("Accept", "application/json")
                .GET();
        if (apiKey != null && !apiKey.isBlank()) req.header("Authorization", "Bearer " + apiKey);
        HttpResponse<String> res = CLIENT.send(req.build(), HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 != 2) throw new AiServerException(apiKey == null, res.statusCode(), res.body());
        return parse(res.body());
    }

    static List<String> parse(String body) {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        JsonArray data = root.has("data") && root.get("data").isJsonArray() ? root.getAsJsonArray("data") : new JsonArray();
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
    }

    /** The address that lists the models, from the address requests are sent to. */
    static String listUrl(String chatUrl) {
        String u = chatUrl == null ? "" : chatUrl.trim();
        if (u.isEmpty()) return "https://api.openai.com/v1/models";
        int idx = u.indexOf("/chat/completions");
        if (idx >= 0) return u.substring(0, idx) + "/models";
        idx = u.indexOf("/api/chat");   // Ollama's own address; the list is the same one as the others' under /v1
        if (idx >= 0) return u.substring(0, idx) + "/v1/models";
        if (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u.endsWith("/models") ? u : u + "/models";
    }
}
