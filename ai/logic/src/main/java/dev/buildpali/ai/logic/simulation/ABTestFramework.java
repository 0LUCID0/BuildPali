package dev.buildpali.ai.logic.simulation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * A/B 테스트 프레임워크
 *
 * 두 가지 AI 전략을 자동으로 비교 평가합니다.
 */
public class ABTestFramework {

    /**
     * 테스트 변수(Variant) - 테스트할 전략 하나
     */
    public static class Variant {
        public final String name;
        public final String promptVersion;
        public final Map<String, String> parameters;

        public Variant(String name, String promptVersion) {
            this.name = name;
            this.promptVersion = promptVersion;
            this.parameters = new HashMap<>();
        }

        public Variant withParameter(String key, String value) {
            parameters.put(key, value);
            return this;
        }

        @Override
        public String toString() {
            return String.format("Variant[%s v%s]", name, promptVersion);
        }
    }

    /**
     * A/B 테스트 설정
     */
    public static class ABTestConfig {
        public final String testId;
        public final String testName;
        public final int sampleSize;
        public final List<String> testCommands;
        public final double confidenceLevel;  // 0.95 = 95%

        public ABTestConfig(String testId, String testName, int sampleSize, double confidenceLevel) {
            this.testId = testId;
            this.testName = testName;
            this.sampleSize = sampleSize;
            this.testCommands = new ArrayList<>();
            this.confidenceLevel = confidenceLevel;
        }

        public ABTestConfig addTestCommand(String command) {
            testCommands.add(command);
            return this;
        }
    }

    /**
     * 개별 테스트 실행 결과
     */
    public static class TestRunResult {
        public final String variantName;
        public final int runIndex;
        public final OfflineSimulationEngine.SimulationResult simulationResult;
        public final long executionTimeMs;

        public TestRunResult(String variant, int index, OfflineSimulationEngine.SimulationResult sim, long time) {
            this.variantName = variant;
            this.runIndex = index;
            this.simulationResult = sim;
            this.executionTimeMs = time;
        }

        public double getConfidenceScore() {
            return simulationResult.metrics.getConfidenceScore();
        }

        public double getSuccessRate() {
            return simulationResult.metrics.getSuccessRate();
        }
    }

    /**
     * 변수별 테스트 결과
     */
    public static class VariantResult {
        public final String variantName;
        public final List<TestRunResult> runs = new ArrayList<>();

        public VariantResult(String variantName) {
            this.variantName = variantName;
        }

        public void addRun(TestRunResult result) {
            runs.add(result);
        }

        public double getAverageConfidence() {
            return runs.stream()
                .mapToDouble(TestRunResult::getConfidenceScore)
                .average()
                .orElse(0);
        }

        public double getAverageSuccessRate() {
            return runs.stream()
                .mapToDouble(TestRunResult::getSuccessRate)
                .average()
                .orElse(0);
        }

        public double getAverageExecutionTime() {
            return runs.stream()
                .mapToDouble(r -> r.executionTimeMs)
                .average()
                .orElse(0);
        }

        public double getStandardDeviation() {
            if (runs.isEmpty()) return 0.0;
            double avg = getAverageConfidence();
            double sumSqDiff = 0.0;
            for (TestRunResult r : runs) {
                double diff = r.getConfidenceScore() - avg;
                sumSqDiff += diff * diff;
            }
            return Math.sqrt(sumSqDiff / runs.size());
        }
    }

    /**
     * A/B 테스트 최종 결과
     */
    public static class ABTestResult {
        public final String testId;
        public final String testName;
        public final VariantResult variantA;
        public final VariantResult variantB;
        public final long testStartTime;
        public final long testEndTime;

        public ABTestResult(String id, String name, VariantResult a, VariantResult b) {
            this.testId = id;
            this.testName = name;
            this.variantA = a;
            this.variantB = b;
            this.testStartTime = System.currentTimeMillis();
            this.testEndTime = System.currentTimeMillis();
        }

        /**
         * 우승 변수 결정 (신뢰도 기준)
         */
        public String getWinner() {
            double scoreA = variantA.getAverageConfidence();
            double scoreB = variantB.getAverageConfidence();

            if (Math.abs(scoreA - scoreB) < 2.0) {
                return "TIE";  // 차이가 2% 미만
            }
            return scoreA > scoreB ? variantA.variantName : variantB.variantName;
        }

        /**
         * 통계적 유의성 검사 (t-test)
         */
        public double getStatisticalSignificance() {
            List<Double> scoresA = variantA.runs.stream()
                .map(TestRunResult::getConfidenceScore)
                .collect(Collectors.toList());
            List<Double> scoresB = variantB.runs.stream()
                .map(TestRunResult::getConfidenceScore)
                .collect(Collectors.toList());

            return performTTest(scoresA, scoresB);
        }

        /**
         * t-test 값 계산 (간단한 구현)
         */
        private double performTTest(List<Double> a, List<Double> b) {
            if (a.isEmpty() || b.isEmpty()) return 0.0;
            double meanA = a.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            double meanB = b.stream().mapToDouble(Double::doubleValue).average().orElse(0);

            double sumSqA = 0.0;
            for (double x : a) {
                double diff = x - meanA;
                sumSqA += diff * diff;
            }
            double varA = sumSqA / a.size();

            double sumSqB = 0.0;
            for (double x : b) {
                double diff = x - meanB;
                sumSqB += diff * diff;
            }
            double varB = sumSqB / b.size();

            double pooledVar = (varA / a.size()) + (varB / b.size());
            if (pooledVar == 0) return 0;

            return Math.abs((meanA - meanB) / Math.sqrt(pooledVar));
        }

        /**
         * 개선율 계산 (%)
         */
        public double getImprovementPercentage() {
            double baseScore = Math.min(
                variantA.getAverageConfidence(),
                variantB.getAverageConfidence()
            );
            double improvedScore = Math.max(
                variantA.getAverageConfidence(),
                variantB.getAverageConfidence()
            );

            if (baseScore == 0) return improvedScore > 0 ? 100 : 0;
            return ((improvedScore - baseScore) / baseScore) * 100;
        }

        /**
         * 상세 리포트
         */
        public String generateReport() {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("=== A/B Test Results: %s ===\n\n", testName));

            sb.append("📊 Variant A\n");
            sb.append(String.format("  Name: %s\n", variantA.variantName));
            sb.append(String.format("  Samples: %d\n", variantA.runs.size()));
            sb.append(String.format("  Avg confidence: %.2f\n", variantA.getAverageConfidence()));
            sb.append(String.format("  Avg success rate: %.1f%%\n", variantA.getAverageSuccessRate()));
            sb.append(String.format("  Std deviation: %.2f\n", variantA.getStandardDeviation()));
            sb.append(String.format("  Avg execution time: %.0fms\n\n", variantA.getAverageExecutionTime()));

            sb.append("📊 Variant B\n");
            sb.append(String.format("  Name: %s\n", variantB.variantName));
            sb.append(String.format("  Samples: %d\n", variantB.runs.size()));
            sb.append(String.format("  Avg confidence: %.2f\n", variantB.getAverageConfidence()));
            sb.append(String.format("  Avg success rate: %.1f%%\n", variantB.getAverageSuccessRate()));
            sb.append(String.format("  Std deviation: %.2f\n", variantB.getStandardDeviation()));
            sb.append(String.format("  Avg execution time: %.0fms\n\n", variantB.getAverageExecutionTime()));

            sb.append("🏆 Results\n");
            sb.append(String.format("  Winner: %s\n", getWinner()));
            sb.append(String.format("  Improvement: %.2f%%\n", getImprovementPercentage()));
            sb.append(String.format("  Statistical significance: %.2f (significant if p<0.05)\n", getStatisticalSignificance()));

            return sb.toString();
        }
    }

    private final ExecutorService executor;

    public ABTestFramework() {
        this.executor = Executors.newFixedThreadPool(4);
    }

    /**
     * A/B 테스트 실행
     */
    public ABTestResult runTest(ABTestConfig config, Variant variantA, Variant variantB) {
        System.out.println(String.format("🧪 A/B test starting: %s", config.testName));
        System.out.println(String.format("  Variant A: %s", variantA.name));
        System.out.println(String.format("  Variant B: %s", variantB.name));
        System.out.println(String.format("  Sample size: %d", config.sampleSize));
        System.out.println();

        VariantResult resultA = executeVariant(variantA, config);
        VariantResult resultB = executeVariant(variantB, config);

        ABTestResult result = new ABTestResult(config.testId, config.testName, resultA, resultB);

        System.out.println(result.generateReport());

        return result;
    }

    /**
     * 변수별 테스트 실행
     */
    private VariantResult executeVariant(Variant variant, ABTestConfig config) {
        VariantResult result = new VariantResult(variant.name);

        // 병렬로 여러 시뮬레이션 실행
        List<Future<TestRunResult>> futures = new ArrayList<>();

        for (int i = 0; i < config.sampleSize; i++) {
            final int runIndex = i;
            Future<TestRunResult> future = executor.submit(() -> {
                long startTime = System.currentTimeMillis();

                OfflineSimulationEngine engine = new OfflineSimulationEngine();
                engine.startSimulation(variant.name + "_" + runIndex);

                for (String command : config.testCommands) {
                    engine.executeCommand(command);
                }

                OfflineSimulationEngine.SimulationResult simResult = engine.endSimulation();

                long endTime = System.currentTimeMillis();
                return new TestRunResult(variant.name, runIndex, simResult, endTime - startTime);
            });

            futures.add(future);
        }

        // 모든 결과 수집
        for (Future<TestRunResult> future : futures) {
            try {
                TestRunResult runResult = future.get(30, TimeUnit.SECONDS);
                result.addRun(runResult);
                System.out.print("."); // 진행 상황 표시
            } catch (TimeoutException e) {
                System.out.println("⚠️  Timeout: " + e.getMessage());
            } catch (Exception e) {
                System.out.println("❌ Error: " + e.getMessage());
            }
        }

        System.out.println();
        return result;
    }

    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
        }
    }
}

