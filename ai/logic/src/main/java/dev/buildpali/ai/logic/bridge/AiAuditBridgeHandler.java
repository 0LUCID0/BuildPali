package dev.buildpali.ai.logic.bridge;

import dev.buildpali.ai.logic.analysis.evaluation.AntiBiasBuildEvaluator;
import dev.buildpali.ai.logic.analysis.evaluation.BuildEvaluationRequest;
import dev.buildpali.ai.logic.analysis.evaluation.BuildEvaluationResult;
import dev.buildpali.ai.logic.analysis.evaluation.EvaluationDimension;
import dev.buildpali.ai.logic.analysis.evaluation.PlatformBuildScorer;
import dev.buildpali.ai.logic.analysis.evaluation.PlatformScorerRegistry;
import dev.buildpali.api.network.BridgeConnection;
import java.util.function.Consumer;
import dev.buildpali.api.network.BridgeClientRegistry;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * AI 감사 리포트 요청(BUILDPALI_AUDIT_REQ)을 구독하고 처리하는 플랫폼 독립적인 브리지 핸들러.
 */
public final class AiAuditBridgeHandler {
    private static final Logger LOG = LoggerFactory.getLogger("buildpali-ai");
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
                JsonObject response = new JsonObject();
                response.addProperty("type", "BUILDPALI_AUDIT_RES");
                response.addProperty("evaluated", false);
                response.addProperty("passed", false);
                JsonArray notesArray = new JsonArray();
                notesArray.add("No active platform build scorer or player selection available.");
                response.add("notes", notesArray);
                BridgeConnection conn = BridgeClientRegistry.getConnection();
                if (conn != null) {
                    conn.sendMessage(gson.toJson(response));
                }
                return;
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

            List<String> highVarianceBlocks = new ArrayList<>();

            JsonObject response = new JsonObject();
            response.addProperty("type", "BUILDPALI_AUDIT_RES");
            response.addProperty("evaluated", true);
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
            LOG.warn("Failed to process and send dynamic build audit report", e);
        }
    }
}
