package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Minimal OpenAI/local LLM chat client for generating BuildPali commands.
 */
public final class AiService {
    private static final Logger LOG = LoggerFactory.getLogger(AiService.class);
    private static final java.util.regex.Pattern NEWLINE_PATTERN = java.util.regex.Pattern.compile("\\r?\\n");

    /** Top-level {@code bp} subcommands the AI is allowed to emit; anything else is prose/hallucination and dropped. */
    private static final java.util.Set<String> KNOWN_SUBCOMMANDS = java.util.Set.of(
            "gen", "shape", "edit", "sel", "clip", "terrain", "brush", "util", "schem");

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public AiResponse chatConversation(
            AiConfig config,
            List<AiSessionMessage> history,
            String prompt,
            String context,
            String localeCode
    ) throws Exception {
        return chatInternal(config, history, prompt, context, true, localeCode, null);
    }

    public AiResponse chatConversation(
            AiConfig config,
            List<AiSessionMessage> history,
            String prompt,
            String context
    ) throws Exception {
        return chatInternal(config, history, prompt, context, true, null, null);
    }

    public AiResponse chat(
            AiConfig config,
            List<AiSessionMessage> history,
            String prompt,
            String context
    ) throws Exception {
        return chatInternal(config, history, prompt, context, false, null, null);
    }

    public AiResponse chatWithStrategy(
            AiConfig config,
            List<AiSessionMessage> history,
            String prompt,
            String context,
            String strategyId
    ) throws Exception {
        return chatInternal(config, history, prompt, context, false, null, strategyId);
    }

    /**
     * Module pipeline path where caller provides a full custom system prompt.
     */
    public AiResponse chatWithSystemPrompt(
            AiConfig config,
            List<AiSessionMessage> history,
            String systemPrompt,
            String prompt
    ) throws Exception {
        if (systemPrompt == null || systemPrompt.isEmpty()) {
            return new AiResponse("", new ArrayList<>());
        }
        return sendRequest(config, history, systemPrompt, prompt, false);
    }

    private AiResponse chatInternal(
            AiConfig config,
            List<AiSessionMessage> history,
            String prompt,
            String context,
            boolean conversational,
            String localeCode,
            String strategyId
    ) throws Exception {
        String systemPrompt;
        if (conversational) {
            String languageName = languageNameFromLocale(localeCode);
            systemPrompt = """
                You are BuildPali AI. Answer the user's question concisely and helpfully.
                Avoid returning commands unless explicitly requested.
                Respond in %s.
                Context: %s
                """.formatted(languageName, context == null ? "" : context);
        } else {
            systemPrompt = """
                You are BuildPali AI - generate BuildPali building commands only.
                Rules:
                - Return commands only, one per line.
                - Never output /bp ai commands.
                - Prefer @offset + /bp shape commands.
                Context: %s
                """.formatted(context == null ? "" : context);
        }

        systemPrompt = augmentWithStrategyHints(systemPrompt, conversational, strategyId);
        return sendRequest(config, history, systemPrompt, prompt, conversational);
    }

    private AiResponse sendRequest(
            AiConfig config,
            List<AiSessionMessage> history,
            String systemPrompt,
            String prompt,
            boolean conversational
    ) throws Exception {
        JsonObject body = new JsonObject();
        boolean reasoning = false;
        if (config.isUseLocalLlm()) {
            body.addProperty("model", config.getLocalLlmModel());
            body.addProperty("stream", false);
        } else {
            String model = config.getModel();
            body.addProperty("model", model);
            reasoning = isReasoningModel(model);
        }
        if (!reasoning) {
            body.addProperty("temperature", config.getTemperature());   // o-series reasoning models reject temperature
        }
        // reasoning models renamed the token cap to max_completion_tokens; sending max_tokens is a 400
        body.addProperty(reasoning ? "max_completion_tokens" : "max_tokens", config.getMaxTokens());

        JsonArray messages = new JsonArray();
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
        user.addProperty("content", prompt == null ? "" : prompt);
        messages.add(user);
        body.add("messages", messages);

        String url = config.isUseLocalLlm() ? config.getLocalLlmUrl() : config.getBaseUrl();
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json");

        if (!config.isUseLocalLlm() && config.hasApiKey()) {
            builder.header("Authorization", "Bearer " + config.getOpenAiApiKey());
        }

        HttpRequest req = builder
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 != 2) {
            throw new IllegalStateException(
                    (config.isUseLocalLlm() ? "Local LLM" : "Cloud LLM")
                            + " HTTP " + res.statusCode() + ": " + res.body());
        }

        String content = extractContent(res.body());
        List<String> commands = conversational ? List.of() : extractCommands(content);
        return new AiResponse(content, commands);
    }

    private static String augmentWithStrategyHints(String basePrompt, boolean conversational, String strategyId) {
        if (basePrompt == null || basePrompt.isEmpty() || conversational || strategyId == null || strategyId.isBlank()) {
            return basePrompt;
        }

        String key = strategyId.toLowerCase(Locale.ROOT);
        if ("cot".equals(key)) {
            return basePrompt + "\n\nstrategyLearning_STRATEGY: cot\n"
                    + "Do a short internal 3-step plan (layout -> materials -> sequence), then output commands only.";
        }
        if ("fewshot".equals(key)) {
            return basePrompt + "\n\nstrategyLearning_STRATEGY: fewshot\n"
                    + "Follow compact pattern: foundation -> shell -> hollow -> roof -> details.";
        }
        return basePrompt + "\n\nstrategyLearning_STRATEGY: baseline";
    }

    private String extractContent(String body) {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();

            if (root.has("choices") && root.get("choices").isJsonArray()) {
                JsonArray choices = root.getAsJsonArray("choices");
                if (choices != null && !choices.isEmpty()) {
                    JsonObject choice = choices.get(0).getAsJsonObject();
                    if (choice.has("message")) {
                        JsonObject message = choice.getAsJsonObject("message");
                        if (message.has("content")) {
                            return message.get("content").getAsString();
                        }
                    }
                }
            }

            if (root.has("message")) {
                JsonObject message = root.getAsJsonObject("message");
                if (message.has("content")) {
                    return message.get("content").getAsString();
                }
            }

            LOG.warn("LLM response has no content field: {}", abbreviate(body));
            return "";
        } catch (Exception e) {
            LOG.warn("Failed to parse LLM response ({}): {}", e.getMessage(), abbreviate(body));
            return "";
        }
    }

    private static String abbreviate(String s) {
        if (s == null) return "null";
        return s.length() > 500 ? s.substring(0, 500) + "…" : s;
    }

    private static boolean isReasoningModel(String model) {
        if (model == null) return false;
        return model.toLowerCase(Locale.ROOT).matches("^o\\d.*");   // o1, o3, o4, … (OpenAI reasoning family)
    }

    private List<String> extractCommands(String raw) {
        List<String> commands = new ArrayList<>();
        if (raw == null) {
            return commands;
        }

        int lineNum = 0;
        for (String line : NEWLINE_PATTERN.split(raw)) {
            lineNum++;
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }

            if (trimmed.startsWith("-")) trimmed = trimmed.substring(1).trim();
            if (trimmed.startsWith("*")) trimmed = trimmed.substring(1).trim();
            if (trimmed.startsWith("`") && trimmed.endsWith("`") && trimmed.length() > 2) {
                trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
            }

            if (trimmed.toLowerCase(Locale.ROOT).startsWith("@offset ")) {
                commands.add(trimmed);
                continue;
            }

            if (trimmed.startsWith("/")) {
                trimmed = trimmed.substring(1).trim();
            }

            if (trimmed.equalsIgnoreCase("noop") || trimmed.equalsIgnoreCase("bp noop") || trimmed.isEmpty()) {
                continue;
            }

            String lowerTrimmed = trimmed.toLowerCase(Locale.ROOT);
            if (lowerTrimmed.startsWith("bp ai ") || lowerTrimmed.startsWith("ai ")) {
                continue;
            }

            if (!trimmed.startsWith("bp ")) {
                if (trimmed.startsWith("bp")) {
                    trimmed = "bp " + trimmed.substring(2).trim();
                } else {
                    trimmed = "bp " + trimmed;
                }
            }

            if (!trimmed.startsWith("bp ")) {
                LOG.debug("Skip malformed command at line {}: {}", lineNum, line);
                continue;
            }

            String sub = trimmed.substring(3).trim();
            int sp = sub.indexOf(' ');
            String head = (sp >= 0 ? sub.substring(0, sp) : sub).toLowerCase(Locale.ROOT);
            if (!KNOWN_SUBCOMMANDS.contains(head)) {
                LOG.debug("Skip non-build line {} (unknown subcommand '{}'): {}", lineNum, head, line);
                continue;
            }

            commands.add("@offset 0 0 0 " + trimmed);
        }

        return commands;   // keep order and legitimate repeats (no distinct(): identical ops can be intentional)
    }

    private static String languageNameFromLocale(String localeCode) {
        if (localeCode == null || localeCode.isBlank()) {
            return "English";
        }
        String lc = localeCode.toLowerCase(Locale.ROOT);
        if (lc.startsWith("ko")) return "Korean";
        if (lc.startsWith("ja")) return "Japanese";
        if (lc.startsWith("zh_cn") || lc.startsWith("zh-hans") || lc.startsWith("zh")) return "Simplified Chinese";
        if (lc.startsWith("zh_tw") || lc.startsWith("zh-hant")) return "Traditional Chinese";
        if (lc.startsWith("fr")) return "French";
        if (lc.startsWith("de")) return "German";
        if (lc.startsWith("es")) return "Spanish";
        if (lc.startsWith("ru")) return "Russian";
        if (lc.startsWith("pt_br") || lc.startsWith("pt")) return "Portuguese";
        if (lc.startsWith("it")) return "Italian";
        if (lc.startsWith("nl")) return "Dutch";
        if (lc.startsWith("pl")) return "Polish";
        if (lc.startsWith("tr")) return "Turkish";
        return "English";
    }
}
