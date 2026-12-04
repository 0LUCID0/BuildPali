package dev.buildpali.ai.logic.analysis.evaluation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins that the build evaluator rejects low safety or performance and penalises a gap between visible and hidden scores. */
class AntiBiasBuildEvaluatorTest {

    @Test
    void failsWhenCriticalSafetyOrPerformanceAreBelowThreshold() {
        AntiBiasBuildEvaluator evaluator = new AntiBiasBuildEvaluator();

        BuildEvaluationRequest request = BuildEvaluationRequest.builder()
            .score(EvaluationDimension.AESTHETICS, 92)
            .score(EvaluationDimension.FUNCTIONALITY, 88)
            .score(EvaluationDimension.STRUCTURAL_QUALITY, 90)
            .score(EvaluationDimension.CONTEXT_FIT, 85)
            .score(EvaluationDimension.SURVIVAL_SAFETY, 40)
            .score(EvaluationDimension.PERFORMANCE, 50)
            .hiddenAuditScore(75)
            .humanReviewScore(80)
            .similarityToRecentBuilds(0.2)
            .build();

        BuildEvaluationResult result = evaluator.evaluate(request);

        assertFalse(result.isPassed());
        assertTrue(result.getNotes().stream().anyMatch(n -> n.contains("Rejected")));
    }

    @Test
    void appliesPenaltyWhenVisibleAndHiddenScoresHaveLargeGap() {
        AntiBiasBuildEvaluator evaluator = new AntiBiasBuildEvaluator();

        BuildEvaluationRequest request = BuildEvaluationRequest.builder()
            .score(EvaluationDimension.AESTHETICS, 95)
            .score(EvaluationDimension.FUNCTIONALITY, 80)
            .score(EvaluationDimension.STRUCTURAL_QUALITY, 85)
            .score(EvaluationDimension.CONTEXT_FIT, 80)
            .score(EvaluationDimension.SURVIVAL_SAFETY, 90)
            .score(EvaluationDimension.PERFORMANCE, 90)
            .hiddenAuditScore(55)
            .humanReviewScore(75)
            .similarityToRecentBuilds(0.8)
            .build();

        BuildEvaluationResult result = evaluator.evaluate(request);

        assertTrue(result.getAntiBiasAdjustedScore() < result.getVisibleScore());
        assertTrue(result.getNotes().stream().anyMatch(n -> n.contains("Hidden appreciation penalty")));
    }
}

