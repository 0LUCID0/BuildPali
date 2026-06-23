package dev.buildpali.ai.logic.analysis.evaluation;

import java.util.HashMap;
import java.util.Map;

/**
 * JUnit 런타임 이슈가 있을 때 수동으로 핵심 로직을 검증하는 스모크 하네스입니다.
 */
public final class EvaluationSmokeHarness {

    public static void main(String[] args) {
        AntiBiasBuildEvaluator evaluator = new AntiBiasBuildEvaluator();
        BuildEvaluationRequest request = BuildEvaluationRequest.builder()
            .score(EvaluationDimension.AESTHETICS, 90)
            .score(EvaluationDimension.FUNCTIONALITY, 82)
            .score(EvaluationDimension.STRUCTURAL_QUALITY, 84)
            .score(EvaluationDimension.CONTEXT_FIT, 80)
            .score(EvaluationDimension.SURVIVAL_SAFETY, 88)
            .score(EvaluationDimension.PERFORMANCE, 86)
            .hiddenAuditScore(80)
            .humanReviewScore(85)
            .similarityToRecentBuilds(0.35)
            .build();

        BuildEvaluationResult result = evaluator.evaluate(request);
        if (!result.isPassed()) {
            throw new IllegalStateException("Expected pass result but got fail: " + result.getNotes());
        }

        ResourcePackColorVarianceDetector detector = new ResourcePackColorVarianceDetector();
        Map<String, Map<String, Integer>> packColors = new HashMap<String, Map<String, Integer>>();
        Map<String, Integer> vanilla = new HashMap<String, Integer>();
        vanilla.put("minecraft:oak_planks", 0xAF8F55);
        packColors.put("vanilla", vanilla);
        Map<String, Integer> dark = new HashMap<String, Integer>();
        dark.put("minecraft:oak_planks", 0x6C4C24);
        packColors.put("dark", dark);
        Map<String, Integer> cartoon = new HashMap<String, Integer>();
        cartoon.put("minecraft:oak_planks", 0xFFCC66);
        packColors.put("cartoon", cartoon);

        Map<String, ResourcePackColorVarianceDetector.ColorVariance> variance = detector.detectVariance(
            packColors
        );

        ResourcePackColorVarianceDetector.ColorVariance oak = variance.get("minecraft:oak_planks");
        if (oak == null || !oak.isHighVariance()) {
            throw new IllegalStateException("Expected oak_planks to have high color variance.");
        }

        System.out.println("Evaluation smoke harness passed.");
    }
}

