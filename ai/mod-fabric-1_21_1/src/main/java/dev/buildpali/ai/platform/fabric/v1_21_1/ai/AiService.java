package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Minimal OpenAI chat client for generating BuildPali commands.
 */
public final class AiService {
    private final HttpClient client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    public AiResponse chat(AiConfig config, List<AiSessionMessage> history, String prompt, String context) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("model", config.getModel());
        body.addProperty("temperature", config.getTemperature());
        body.addProperty("max_tokens", config.getMaxTokens());

        JsonArray messages = new JsonArray();

        String systemPrompt = """
            You are BuildPali AI. Convert the user's request into BuildPali commands (/bp ...).
            Always return concise commands, one per line. Do not include code fences.
            If no safe action exists, reply with "bp noop".
            Context: %s
            """.formatted(context == null ? "" : context);
        JsonObject sys = new JsonObject();
        sys.addProperty("role", "system");
        sys.addProperty("content", systemPrompt);
        messages.add(sys);

        if (history != null) {
            for (AiSessionMessage msg : history) {
                JsonObject m = new JsonObject();
                m.addProperty("role", msg.role());
                m.addProperty("content", msg.content());
                messages.add(m);
            }
        }

        JsonObject user = new JsonObject();
        user.addProperty("role", "user");
        user.addProperty("content", prompt);
        messages.add(user);

        body.add("messages", messages);

        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(config.getBaseUrl()))
            .timeout(Duration.ofSeconds(30))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + config.getOpenAiApiKey())
            .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
            .build();

        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 != 2) {
            throw new IllegalStateException("OpenAI HTTP " + res.statusCode() + ": " + res.body());
        }

        String content = extractContent(res.body());
        List<String> commands = extractCommands(content);
        return new AiResponse(content, commands);
    }

    private String extractContent(String body) {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            JsonArray choices = root.getAsJsonArray("choices");
            if (choices == null || choices.isEmpty()) return "";
            JsonObject message = choices.get(0).getAsJsonObject().getAsJsonObject("message");
            return message == null ? "" : message.get("content").getAsString();
        } catch (Exception e) {
            return "";
        }
    }

    private List<String> extractCommands(String raw) {
        List<String> commands = new ArrayList<>();
        if (raw == null) return commands;
        for (String line : raw.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            if (trimmed.startsWith("-")) trimmed = trimmed.substring(1).trim();
            if (trimmed.startsWith("*")) trimmed = trimmed.substring(1).trim();
            if (trimmed.startsWith("`") && trimmed.endsWith("`") && trimmed.length() > 2) {
                trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
            }
            if (trimmed.startsWith("/")) trimmed = trimmed.substring(1).trim();
            boolean looksLikeCommand = trimmed.startsWith("bp ")
                || trimmed.startsWith("bp.")
                || trimmed.startsWith("bp_")
                || trimmed.startsWith("bp");
            if (!looksLikeCommand) {
                String lower = trimmed.toLowerCase(Locale.ROOT);
                if (lower.startsWith("edit ") || lower.startsWith("shape ") || lower.startsWith("sel ")
                    || lower.startsWith("clip ") || lower.startsWith("terrain ") || lower.startsWith("ai ")
                    || lower.startsWith("gen ") || lower.startsWith("brush ") || lower.startsWith("util ")
                    || lower.startsWith("job ") || lower.startsWith("nav ")) {
                    trimmed = "bp " + trimmed;
                } else {
                    continue;
                }
            }
            if (!trimmed.startsWith("bp ")) {
                trimmed = trimmed.startsWith("bp") ? ("bp " + trimmed.substring(2).trim()) : "bp " + trimmed;
            }
            commands.add(trimmed);
        }
        return commands.stream().distinct().collect(Collectors.toList());
    }
}
