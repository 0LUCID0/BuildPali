package dev.buildpali.ai.logic.agent;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.*;

/**
 * LLM 응답 텍스트에서 도구 호출(Tool Call) JSON 블록을 추출하고 파싱하는 유틸리티.
 */
public final class ToolCallParser {

    private static final Gson GSON = new Gson();

    private ToolCallParser() {}

    public static final class ParsedToolCall {
        public final String toolName;
        public final Map<String, Object> parameters;

        public ParsedToolCall(String toolName, Map<String, Object> parameters) {
            this.toolName = toolName;
            this.parameters = parameters == null ? Collections.<String, Object>emptyMap() : parameters;
        }
    }

    /**
     * 텍스트 응답에서 도구 호출 목록을 파싱한다.
     */
    public static List<ParsedToolCall> parseToolCalls(String rawResponse) {
        List<ParsedToolCall> results = new ArrayList<>();
        if (rawResponse == null || rawResponse.trim().isEmpty()) {
            return results;
        }

        // 1. ```json ... ``` 코드 블록 탐색
        List<String> jsonBlocks = extractCodeBlocks(rawResponse, "json");
        if (jsonBlocks.isEmpty()) {
            // 코드 블록이 없으면 전체 텍스트에서 { ... } 혹은 [ ... ] 직접 탐색
            jsonBlocks = extractJsonSnippets(rawResponse);
        }

        for (String block : jsonBlocks) {
            try {
                JsonElement element = JsonParser.parseString(block);
                if (element.isJsonObject()) {
                    JsonObject obj = element.getAsJsonObject();
                    if (obj.has("tool")) {
                        String name = obj.get("tool").getAsString();
                        Map<String, Object> params = new LinkedHashMap<>();
                        if (obj.has("parameters") && obj.get("parameters").isJsonObject()) {
                            params = toMap(obj.getAsJsonObject("parameters"));
                        }
                        results.add(new ParsedToolCall(name, params));
                    }
                } else if (element.isJsonArray()) {
                    JsonArray arr = element.getAsJsonArray();
                    for (JsonElement item : arr) {
                        if (item.isJsonObject() && item.getAsJsonObject().has("tool")) {
                            JsonObject obj = item.getAsJsonObject();
                            String name = obj.get("tool").getAsString();
                            Map<String, Object> params = new LinkedHashMap<>();
                            if (obj.has("parameters") && obj.get("parameters").isJsonObject()) {
                                params = toMap(obj.getAsJsonObject("parameters"));
                            }
                            results.add(new ParsedToolCall(name, params));
                        }
                    }
                }
            } catch (Exception ignored) {
                // 파싱 불가능한 텍스트 블록은 무시
            }
        }

        return results;
    }

    private static List<String> extractCodeBlocks(String text, String language) {
        List<String> blocks = new ArrayList<>();
        String marker = "```" + language;
        int idx = 0;
        while ((idx = text.indexOf(marker, idx)) != -1) {
            int start = idx + marker.length();
            int end = text.indexOf("```", start);
            if (end != -1) {
                blocks.add(text.substring(start, end).trim());
                idx = end + 3;
            } else {
                break;
            }
        }
        return blocks;
    }

    private static List<String> extractJsonSnippets(String text) {
        List<String> snippets = new ArrayList<>();
        int openBrace = text.indexOf('{');
        int closeBrace = text.lastIndexOf('}');
        if (openBrace != -1 && closeBrace > openBrace) {
            snippets.add(text.substring(openBrace, closeBrace + 1));
        }
        return snippets;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> toMap(JsonObject obj) {
        return GSON.fromJson(obj, Map.class);
    }
}
