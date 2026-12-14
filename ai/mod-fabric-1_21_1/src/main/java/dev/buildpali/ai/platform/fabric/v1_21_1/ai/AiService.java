package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.ai.logic.tools.ToolRegistry;
import dev.buildpali.core.logic.command.form.CommandGrammar;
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
        return chatInternal(config, history, prompt, context, true, localeCode, null, null);
    }

    public AiResponse chatConversation(
            AiConfig config,
            List<AiSessionMessage> history,
            String prompt,
            String context
    ) throws Exception {
        return chatInternal(config, history, prompt, context, true, null, null, null);
    }

    public AiResponse chat(
            AiConfig config,
            List<AiSessionMessage> history,
            String prompt,
            String context
    ) throws Exception {
        return chatInternal(config, history, prompt, context, false, null, null, null);
    }

    public AiResponse chat(
            AiConfig config,
            List<AiSessionMessage> history,
            String prompt,
            String context,
            String base64Image
    ) throws Exception {
        return chatInternal(config, history, prompt, context, false, null, null, base64Image);
    }

    public AiResponse chat(
            AiConfig config,
            List<AiSessionMessage> history,
            String prompt,
            String context,
            String localeCode,
            String base64Image
    ) throws Exception {
        return chatInternal(config, history, prompt, context, false, localeCode, null, base64Image);
    }

    public AiResponse chatWithStrategy(
            AiConfig config,
            List<AiSessionMessage> history,
            String prompt,
            String context,
            String strategyId
    ) throws Exception {
        return chatInternal(config, history, prompt, context, false, null, strategyId, null);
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
        return sendRequest(config, history, systemPrompt, prompt, false, null);
    }

    private AiResponse chatInternal(
            AiConfig config,
            List<AiSessionMessage> history,
            String prompt,
            String context,
            boolean conversational,
            String localeCode,
            String strategyId,
            String base64Image
    ) throws Exception {
        String languageName = languageNameFromLocale(localeCode);
        String systemPrompt;
        if (conversational) {
            systemPrompt = """
                You are BuildPali AI. Answer the user's question concisely and helpfully.
                Avoid returning commands unless explicitly requested.
                Respond in %s.
                Context: %s
                """.formatted(languageName, context == null ? "" : context);
        } else {
            boolean useTools = !config.isUseLocalLlm() && config.isEnableNativeTools();
            boolean useGrammar = config.isUseLocalLlm() && config.isUseConstrainedGrammar();
            String toolsRule = useTools
                ? "- Tool calls (when tools schema is active): prefer `build_shape`, `fill_cuboid`, `synthesize_parametric_form`, `place_opening`, `place_blocks`, `search_blocks`, `generate_gradient`, `solve_lighting_distribution`, `repair_structural_integrity`, `evaluate_aesthetics`. Run `evaluate_aesthetics` after main structure placement.\n"
                : "";
            String grammarRule = useGrammar
                ? "\n### 4. Structured JSON Output:\n"
                    + "- Return valid JSON matching the schema: {\"summary\":\"<1-2 sentence explanation>\",\"commands\":[{\"command\":\"<exact bp path from reference>\",\"args\":\"<space-separated concrete argument values, or empty string>\"}]}.\n"
                    + "- Put ONLY argument values in \"args\" (never repeat the command path or leading slashes).\n"
                : "";
            systemPrompt = """
                You are BuildPali AI - an autonomous master architect and helpful co-builder in Minecraft.
                Respond concisely in %s.
                Design original, detailed, cohesive Minecraft builds tailored to the user's request with zero hardcoded templates.

                ### 1. BuildPali Commands & Examples:
                %s- Always prefer `/bp` commands over vanilla `/fill`/`/setblock` so edits support undo, masks, patterns, and selections.
                - Use `/bp edit ...` when modifying the player's current selection; use `/bp near ...` only when editing around the player without using the selection.
                - Never write angle-bracket placeholders (`<radius>`, `<block>`); substitute concrete values and valid Minecraft block IDs (`stone`, `grass_block`, `quartz_block`, `moss_block`, `stone_bricks`).
                - Pattern & mask syntax examples:
                  * weighted mix: `weight(70,stone_bricks),weight(30,mossy_stone_bricks)`
                  * height bands: `height(64..64,bedrock,65..68,stone,69..70,dirt)`
                  * per-command mask option: `/bp edit set glass mask=air` or `/bp edit set stone mask=!air`
                  * global masks: `/bp mask set grass_block`, `/bp mask set none`, `/bp mask source stone`
                  * shapes: `/bp generate sphere stone 10`, `/bp generate sphere glass 15 hollow=true`, `/bp generate sphere stone 10 at=100,64,200`
                  * schematics: `/bp schematic save house`, `/bp schematic load house`
                - Use only commands from the reference below; `<opts>` takes `key=value` options and `-x` flags.
                %s
                - `/setblock <x> <y> <z> <blockId>[prop=val,...]` & `/fill <x1> <y1> <z1> <x2> <y2> <z2> <blockId> [hollow|replace]` -> only for fine single-block vanilla details.

                ### 2. Spatial & Architectural Principles (@offset):
                - Use `@offset <dx> <dy> <dz>` before raw `/bp` commands when stacking or offsetting relative to the player anchor (`@offset 0 0 0` at ground level).
                - Build with depth and articulation: separate structural framing from recessed wall infill, vary surface textures organically, add proper openings/stairways, overhangs/roof trim, and grounded supports.

                ### 3. Response Rules:
                - Write all explanations and summaries in %s.
                - If the user is asking a question, chatting, or seeking design/critique advice without requesting block edits, answer directly in natural language and emit NO commands.
                - If the user requests building or editing, output executable commands (one per line) AND include a brief 1-3 sentence natural-language summary explaining the design, placement, or material choices.
                - Never output /bp ai commands.%s

                Context:
                %s
                """.formatted(languageName, toolsRule, commandReferenceBlock(), languageName, grammarRule, context == null ? "" : context);
        }

        systemPrompt = augmentWithStrategyHints(systemPrompt, conversational, strategyId);
        return sendRequest(config, history, systemPrompt, prompt, conversational, base64Image);
    }

    private AiResponse sendRequest(
            AiConfig config,
            List<AiSessionMessage> history,
            String systemPrompt,
            String prompt,
            boolean conversational,
            String base64Image
    ) throws Exception {
        JsonObject body = new JsonObject();
        boolean reasoning = false;
        if (config.isUseLocalLlm()) {
            body.addProperty("model", config.getLocalLlmModel());
            body.addProperty("stream", false);
            if (config.getLocalLlmThink() != null) {
                body.addProperty("think", config.getLocalLlmThink());
            }
            if (!conversational && config.isUseConstrainedGrammar()) {
                JsonObject schema = BpCommandReference.responseJsonSchema();
                if (schema != null) {
                    body.add("format", schema);
                }
            }
            JsonObject options = new JsonObject();
            options.addProperty("num_ctx", 8192);
            options.addProperty("num_predict", Math.max(256, config.getMaxTokens()));
            body.add("options", options);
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
                if (msg.hasImage()) {
                    JsonArray contentArray = new JsonArray();
                    JsonObject textObj = new JsonObject();
                    textObj.addProperty("type", "text");
                    textObj.addProperty("text", msg.content());
                    contentArray.add(textObj);

                    JsonObject imgObj = new JsonObject();
                    imgObj.addProperty("type", "image_url");
                    JsonObject urlObj = new JsonObject();
                    urlObj.addProperty("url", toImageDataUrl(msg.base64Image()));
                    imgObj.add("image_url", urlObj);
                    contentArray.add(imgObj);

                    m.add("content", contentArray);
                } else {
                    m.addProperty("content", msg.content());
                }
                messages.add(m);
            }
        }

        JsonObject user = new JsonObject();
        user.addProperty("role", "user");
        if (base64Image != null && !base64Image.isEmpty()) {
            JsonArray contentArray = new JsonArray();
            JsonObject textObj = new JsonObject();
            textObj.addProperty("type", "text");
            textObj.addProperty("text", prompt == null ? "" : prompt);
            contentArray.add(textObj);

            JsonObject imgObj = new JsonObject();
            imgObj.addProperty("type", "image_url");
            JsonObject urlObj = new JsonObject();
            urlObj.addProperty("url", toImageDataUrl(base64Image));
            imgObj.add("image_url", urlObj);
            contentArray.add(imgObj);

            user.add("content", contentArray);

            if (config.isUseLocalLlm()) {
                JsonArray imagesArr = new JsonArray();
                imagesArr.add(base64Image);
                user.add("images", imagesArr);
            }
        } else {
            user.addProperty("content", prompt == null ? "" : prompt);
        }
        messages.add(user);
        body.add("messages", messages);

        if (config.isEnableNativeTools() && !config.isUseLocalLlm() && !conversational) {
            try {
                String toolsJson = ToolRegistry.createDefault().toOpenAiToolsJson();
                JsonElement toolsElem = JsonParser.parseString(toolsJson);
                if (toolsElem.isJsonArray() && !toolsElem.getAsJsonArray().isEmpty()) {
                    body.add("tools", toolsElem);
                    body.addProperty("tool_choice", "auto");
                }
            } catch (Exception e) {
                LOG.warn("Failed to attach native tools schema to request: {}", e.getMessage());
            }
        }

        String url = config.isUseLocalLlm() ? config.getLocalLlmUrl() : config.getBaseUrl();
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(180))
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

    /** The live build-command reference for the system prompt, or a note while the tree is not learned yet. */
    static String commandReferenceBlock() {
        String ref = BpCommandReference.text();
        return ref.isEmpty() ? "(command reference not loaded yet)" : "Command reference:\n" + ref;
    }

    private static String augmentWithStrategyHints(String basePrompt, boolean conversational, String strategyId) {
        if (basePrompt == null || basePrompt.isEmpty() || conversational || strategyId == null || strategyId.isBlank()) {
            return basePrompt;
        }

        String key = strategyId.toLowerCase(Locale.ROOT);
        if ("cot".equals(key)) {
            return basePrompt + "\n\nstrategyLearning_STRATEGY: cot\n"
                    + "Do a short internal 3-step plan (layout -> materials -> sequence), then output the build commands along with a brief 1-2 sentence summary.";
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
                        StringBuilder contentBuilder = new StringBuilder();
                        if (message.has("content") && !message.get("content").isJsonNull()) {
                            contentBuilder.append(message.get("content").getAsString());
                        }

                        if (message.has("tool_calls") && message.get("tool_calls").isJsonArray()) {
                            JsonArray toolCalls = message.getAsJsonArray("tool_calls");
                            for (JsonElement tcElem : toolCalls) {
                                if (tcElem.isJsonObject()) {
                                    JsonObject tcObj = tcElem.getAsJsonObject();
                                    if (tcObj.has("function")) {
                                        JsonObject fn = tcObj.getAsJsonObject("function");
                                        String fnName = fn.has("name") ? fn.get("name").getAsString() : "";
                                        String fnArgs = fn.has("arguments") ? fn.get("arguments").getAsString() : "{}";
                                        if (!fnName.isEmpty()) {
                                            if (contentBuilder.length() > 0) contentBuilder.append("\n");
                                            contentBuilder.append("```json\n{\n");
                                            contentBuilder.append("  \"tool\": \"").append(fnName).append("\",\n");
                                            contentBuilder.append("  \"parameters\": ").append(fnArgs).append("\n");
                                            contentBuilder.append("}\n```\n");
                                        }
                                    }
                                }
                            }
                        }

                        if (contentBuilder.length() > 0) {
                            return contentBuilder.toString();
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

    private static String toImageDataUrl(String base64) {
        if (base64 == null || base64.isEmpty()) return "data:image/png;base64,";
        if (base64.startsWith("data:image/")) return base64;
        String mime = "image/png";
        if (base64.startsWith("/9j/")) mime = "image/jpeg";
        else if (base64.startsWith("UklGR")) mime = "image/webp";
        else if (base64.startsWith("Qk")) mime = "image/bmp";
        return "data:" + mime + ";base64," + base64;
    }

    private static boolean isReasoningModel(String model) {
        if (model == null) return false;
        return model.toLowerCase(Locale.ROOT).matches("^o\\d.*");   // o1, o3, o4, … (OpenAI reasoning family)
    }

    /** A vanilla build command whose first argument is a coordinate: a number, {@code ~} or {@code ^}. */
    private static final java.util.regex.Pattern VANILLA_COORDS =
        java.util.regex.Pattern.compile("^(?i:setblock|fill|clone)\\s+[-~^0-9]");

    public static List<String> extractCommands(String raw) {
        List<String> commands = new ArrayList<>();
        if (raw == null) {
            return commands;
        }

        List<String> structured = CommandGrammar.parseStructuredCommands(raw);
        if (structured != null) {
            int lineNum = 0;
            for (String line : structured) {
                lineNum++;
                String normalized = normalizeExtractedCommand(line, lineNum, line);
                if (normalized != null) {
                    commands.add(normalized);
                }
            }
            return commands;
        }

        int lineNum = 0;
        for (String line : NEWLINE_PATTERN.split(raw)) {
            lineNum++;
            String normalized = normalizeExtractedCommand(line, lineNum, line);
            if (normalized != null) {
                commands.add(normalized);
            }
        }

        return commands;   // keep order and legitimate repeats (no distinct(): identical ops can be intentional)
    }

    private static String normalizeExtractedCommand(String rawLine, int lineNum, String originalLine) {
        if (rawLine == null) {
            return null;
        }
        String trimmed = rawLine.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("```")) {
            return null;
        }

        if (trimmed.startsWith("-")) trimmed = trimmed.substring(1).trim();
        if (trimmed.startsWith("*")) trimmed = trimmed.substring(1).trim();
        if (trimmed.startsWith("`") && trimmed.endsWith("`") && trimmed.length() > 2) {
            trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
        }

        if (trimmed.toLowerCase(Locale.ROOT).startsWith("@offset ")) {
            return trimmed;
        }

        if (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1).trim();
        }

        if (trimmed.equalsIgnoreCase("noop") || trimmed.equalsIgnoreCase("bp noop") || trimmed.isEmpty()) {
            return null;
        }

        String lowerTrimmed = trimmed.toLowerCase(Locale.ROOT);
        if (lowerTrimmed.startsWith("bp ai ") || lowerTrimmed.startsWith("ai ")) {
            return null;
        }

        if (lowerTrimmed.startsWith("setblock ") || lowerTrimmed.startsWith("fill ") || lowerTrimmed.startsWith("clone ")) {
            // a vanilla command starts with a coordinate; "Fill the area with dirt" is prose
            if (VANILLA_COORDS.matcher(trimmed).find()) return trimmed;
            LOG.debug("Skip prose line {}: {}", lineNum, originalLine);
            return null;
        }

        if (!trimmed.startsWith("bp ")) {
            if (trimmed.startsWith("bp")) {
                trimmed = "bp " + trimmed.substring(2).trim();
            } else {
                trimmed = "bp " + trimmed;
            }
        }

        if (!trimmed.startsWith("bp ")) {
            LOG.debug("Skip malformed command at line {}: {}", lineNum, originalLine);
            return null;
        }

        String sub = trimmed.substring(3).trim();
        int sp = sub.indexOf(' ');
        String head = (sp >= 0 ? sub.substring(0, sp) : sub).toLowerCase(Locale.ROOT);
        if (!BpCommandSet.isKnown(head)) {
            LOG.debug("Skip non-build line {} (unknown subcommand '{}'): {}", lineNum, head, originalLine);
            return null;
        }

        return "@offset 0 0 0 " + trimmed;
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
