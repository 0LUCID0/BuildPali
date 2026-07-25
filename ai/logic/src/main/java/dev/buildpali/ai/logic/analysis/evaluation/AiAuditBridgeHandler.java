package dev.buildpali.ai.logic.analysis.evaluation;
import dev.buildpali.api.network.BridgeConnection;
import java.util.EnumMap;
import java.util.function.Consumer;


import dev.buildpali.api.network.BridgeClientRegistry;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * AI 감사 리포트 요청(BUILDPALI_AUDIT_REQ)을 구독하고 처리하는 플랫폼 독립적인 브리지 핸들러.
 */
public final class AiAuditBridgeHandler {
    private static final Logger LOG = Logger.getLogger(AiAuditBridgeHandler.class.getName());
    private static final Gson gson = new Gson();

    public static void register() {
        BridgeClientRegistry.registerGlobalMessageHandler(new Consumer<String>() {
            @Override
            public void accept(String text) {
                try {
                    JsonObject data = gson.fromJson(text, JsonObject.class);
                    if (data.has("type") && "BUILDPALI_AUDIT_REQ".equals(data.get("type").getAsString())) {
                        handleAuditRequest();
                    }
                } catch (Exception ignored) {}
            }
        });
    }

    private static void handleAuditRequest() {
        try {
            Map<EvaluationDimension, Integer> scores = null;
            PlatformBuildScorer scorer = PlatformScorerRegistry.getScorer();
            if (scorer != null) {
                // Default to empty player id or generic player representation
                scores = scorer.calculateScores("");
            }

            if (scores == null) {
                scores = new EnumMap<>(EvaluationDimension.class);
                scores.put(EvaluationDimension.AESTHETICS, 75);
                scores.put(EvaluationDimension.FUNCTIONALITY, 70);
                scores.put(EvaluationDimension.STRUCTURAL_QUALITY, 75);
                scores.put(EvaluationDimension.CONTEXT_FIT, 80);
                scores.put(EvaluationDimension.SURVIVAL_SAFETY, 85);
                scores.put(EvaluationDimension.PERFORMANCE, 80);
            }

            AntiBiasBuildEvaluator evaluator = new AntiBiasBuildEvaluator();
            BuildEvaluationRequest request = BuildEvaluationRequest.builder()
                .score(EvaluationDimension.AESTHETICS, scores.get(EvaluationDimension.AESTHETICS))
                .score(EvaluationDimension.FUNCTIONALITY, scores.get(EvaluationDimension.FUNCTIONALITY))
                .score(EvaluationDimension.STRUCTURAL_QUALITY, scores.get(EvaluationDimension.STRUCTURAL_QUALITY))
                .score(EvaluationDimension.CONTEXT_FIT, scores.get(EvaluationDimension.CONTEXT_FIT))
                .score(EvaluationDimension.SURVIVAL_SAFETY, scores.get(EvaluationDimension.SURVIVAL_SAFETY))
                .score(EvaluationDimension.PERFORMANCE, scores.get(EvaluationDimension.PERFORMANCE))
                .hiddenAuditScore(75)
                .humanReviewScore(80)
                .similarityToRecentBuilds(0.25)
                .build();

            BuildEvaluationResult result = evaluator.evaluate(request);

            ResourcePackColorVarianceDetector detector = new ResourcePackColorVarianceDetector();
            Map<String, Map<String, Integer>> packColors = new HashMap<>();
            
            Map<String, Integer> vanilla = new HashMap<>();
            vanilla.put("minecraft:oak_planks", 0xAF8F55);
            vanilla.put("minecraft:stone", 0x7F7F7F);
            vanilla.put("minecraft:grass_block", 0x55AF55);
            packColors.put("vanilla", vanilla);

            Map<String, Integer> dark = new HashMap<>();
            dark.put("minecraft:oak_planks", 0x6C4C24);
            dark.put("minecraft:stone", 0x828282);
            dark.put("minecraft:grass_block", 0x337733);
            packColors.put("dark", dark);

            Map<String, Integer> cartoon = new HashMap<>();
            cartoon.put("minecraft:oak_planks", 0xFFCC66);
            cartoon.put("minecraft:stone", 0x7E7E7E);
            cartoon.put("minecraft:grass_block", 0x44D944);
            packColors.put("cartoon", cartoon);

            Map<String, ResourcePackColorVarianceDetector.ColorVariance> variance = detector.detectVariance(packColors);
            List<String> highVarianceBlocks = new ArrayList<>();
            for (Map.Entry<String, ResourcePackColorVarianceDetector.ColorVariance> entry : variance.entrySet()) {
                if (entry.getValue().isHighVariance()) {
                    highVarianceBlocks.add(entry.getKey() + " (mean distance: " + String.format("%.1f", entry.getValue().getAverageDistance()) + ")");
                }
            }

            JsonObject response = new JsonObject();
            response.addProperty("type", "BUILDPALI_AUDIT_RES");
            response.addProperty("visibleScore", result.getVisibleScore());
            response.addProperty("adjustedScore", result.getAntiBiasAdjustedScore());
            response.addProperty("finalScore", result.getFinalScore());
            response.addProperty("passed", result.isPassed());
            
            JsonArray notesArray = new JsonArray();
            for (String note : result.getNotes()) {
                notesArray.add(note);
            }
            response.add("notes", notesArray);

            JsonArray blocksArray = new JsonArray();
            for (String block : highVarianceBlocks) {
                blocksArray.add(block);
            }
            response.add("highVarianceBlocks", blocksArray);

            BridgeConnection conn = BridgeClientRegistry.getConnection();
            if (conn != null && conn.isConnected()) {
                conn.sendMessage(gson.toJson(response));
            }
        } catch (Exception e) {
            LOG.warning("Failed to process and send dynamic build audit report: " + e.getMessage());
        }
    }
}
