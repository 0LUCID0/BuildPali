package dev.buildpali.ai.logic.simulation;

import java.util.List;
import java.util.Arrays;

/**
 * A/B 테스트 및 회귀 감지 테스트
 */
public class ABTestRegressionTest {

    public static void main(String[] args) {
        System.out.println("=== A/B Test & Regression Detection (Day 2) ===\n");

        testABTest();
        testRegressionDetection();
    }

    /**
     * Test 1: A/B 테스트
     */
    private static void testABTest() {
        System.out.println("🧪 Test 1: A/B test - prompt version comparison");
        System.out.println(divider());

        // 테스트 설정
        ABTestFramework.ABTestConfig config = new ABTestFramework.ABTestConfig(
            "ab_test_001",
            "Prompt v1 vs v2 comparison",
            20,  // 샘플 크기 20
            0.95  // 95% 신뢰도
        );

        // 테스트 명령어 추가
        config.addTestCommand("/bp shape sphere stone 15");
        config.addTestCommand("/bp shape cylinder stone_bricks 8 20");
        config.addTestCommand("/bp fill 60%stone,40%cobblestone");
        config.addTestCommand("/bp wand");

        // 변수 정의
        ABTestFramework.Variant variantA = new ABTestFramework.Variant("Control", "v1.0")
            .withParameter("prompt_clarity", "standard")
            .withParameter("context_depth", "normal");

        ABTestFramework.Variant variantB = new ABTestFramework.Variant("Test", "v2.0_improved")
            .withParameter("prompt_clarity", "enhanced")
            .withParameter("context_depth", "deep");

        // 테스트 실행
        ABTestFramework framework = new ABTestFramework();
        ABTestFramework.ABTestResult result = framework.runTest(config, variantA, variantB);

        // 결과 해석
        System.out.println("📈 Interpretation");
        if ("TIE".equals(result.getWinner())) {
            System.out.println("  No significant difference between the two versions");
        } else {
            System.out.println(String.format("  Winner: %s (+%.2f%%)", result.getWinner(), result.getImprovementPercentage()));
        }

        System.out.println(String.format("  p-value: %.4f (lower = more significant)", result.getStatisticalSignificance()));
        System.out.println();

        framework.shutdown();
    }

    /**
     * Test 2: 회귀 감지
     */
    private static void testRegressionDetection() {
        System.out.println("🛡️  Test 2: Regression detection");
        System.out.println(divider());

        // 기준값 설정
        RegressionDetector.BaselineMetrics baseline = RegressionDetector.createDefaultBaseline();
        System.out.println("📊 Baseline (v1.0):");
        baseline.metrics.forEach((k, v) ->
            System.out.println(String.format("  %s: %.2f", k, v))
        );
        System.out.println();

        // 테스트 명령어 준비
        List<String> testCommands = Arrays.asList(
            "/bp shape sphere stone 15",
            "/bp shape cylinder stone_bricks 8 20",
            "/bp fill 60%stone,40%cobblestone"
        );

        // 회귀 감지 실행
        RegressionDetector detector = new RegressionDetector();
        RegressionDetector.RegressionReport report = detector.detectRegression(baseline, testCommands);

        System.out.println(report.getSummary());
        System.out.println();
    }

    private static String divider() {
        char[] chars = new char[50];
        Arrays.fill(chars, '-');
        return new String(chars);
    }
}


