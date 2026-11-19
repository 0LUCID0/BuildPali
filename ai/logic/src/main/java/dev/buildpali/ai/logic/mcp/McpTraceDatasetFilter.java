package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Classifies sanitized MCP JSONL trace entries into positive ({@code approved}),
 * negative ({@code undo} / {@code rejected}), and neutral/filtered buckets for ROADMAP phase 2 evaluation.
 */
public final class McpTraceDatasetFilter {

    private McpTraceDatasetFilter() {}

    public static FilterSummary filter(List<JsonObject> entries) {
        if (entries == null || entries.isEmpty()) {
            return new FilterSummary(
                    Collections.<JsonObject>emptyList(),
                    Collections.<JsonObject>emptyList(),
                    0,
                    0);
        }
        List<JsonObject> positive = new ArrayList<>();
        List<JsonObject> negative = new ArrayList<>();
        int neutral = 0;
        int errors = 0;

        for (JsonObject entry : entries) {
            if (entry == null) {
                continue;
            }
            String outcome = getString(entry, "outcome");
            String resolution = getString(entry, "userResolution");
            if (outcome.startsWith("error:")) {
                errors++;
                continue;
            }
            if ("approved".equals(resolution)) {
                positive.add(entry);
            } else if ("undo".equals(resolution) || "rejected".equals(resolution)) {
                negative.add(entry);
            } else {
                neutral++;
            }
        }
        return new FilterSummary(positive, negative, neutral, errors);
    }

    private static String getString(JsonObject obj, String key) {
        return obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsString() : "";
    }

    public static final class FilterSummary {
        private final List<JsonObject> positiveExamples;
        private final List<JsonObject> negativeExamples;
        private final int neutralCount;
        private final int errorCount;

        public FilterSummary(
                List<JsonObject> positiveExamples,
                List<JsonObject> negativeExamples,
                int neutralCount,
                int errorCount) {
            this.positiveExamples = Collections.unmodifiableList(new ArrayList<>(positiveExamples));
            this.negativeExamples = Collections.unmodifiableList(new ArrayList<>(negativeExamples));
            this.neutralCount = neutralCount;
            this.errorCount = errorCount;
        }

        public List<JsonObject> getPositiveExamples() {
            return positiveExamples;
        }

        public List<JsonObject> getNegativeExamples() {
            return negativeExamples;
        }

        public int getNeutralCount() {
            return neutralCount;
        }

        public int getErrorCount() {
            return errorCount;
        }

        public int getTotalCount() {
            return positiveExamples.size() + negativeExamples.size() + neutralCount + errorCount;
        }

        public double getApprovalRate() {
            int judged = positiveExamples.size() + negativeExamples.size();
            return judged == 0 ? 0.0 : ((double) positiveExamples.size() / judged);
        }
    }
}
