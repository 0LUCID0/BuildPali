package dev.buildpali.ai.logic.simulation;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * 오프라인 시뮬레이션 엔진 테스트
 */
public class OfflineSimulationEngineTest {

    public static void main(String[] args) {
        System.out.println("=== 오프라인 시뮬레이션 엔진 테스트 (Day 1) ===\n");

        testBasicShapes();
        testPatternFilling();
        testMetricsCollection();
        testComplexSimulation();
    }

    /** Java 8 호환 문자열 반복 헬퍼 */
    private static String repeatStr(String s, int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) sb.append(s);
        return sb.toString();
    }

    /**
     * Test 1: 기본 도형 생성
     */
    private static void testBasicShapes() {
        System.out.println("📐 Test 1: 기본 도형 생성");
        System.out.println(repeatStr("─", 50));

        OfflineSimulationEngine engine = new OfflineSimulationEngine();
        engine.startSimulation("test_shapes");

        // 구 생성
        engine.executeCommand("/bp shape sphere stone 20");

        // 원기둥 생성
        engine.executeCommand("/bp shape cylinder oak_log 10 30");

        // 상자 생성
        engine.executeCommand("/bp shape box iron_block 15 15 15");

        OfflineSimulationEngine.SimulationResult result = engine.endSimulation();

        System.out.println("✅ 시뮬레이션 완료");
        System.out.println("  총 블록 배치: " + result.totalBlocks);
        System.out.println("  블록 구성: " + result.blockComposition);
        System.out.println("  신뢰도: " + String.format("%.1f", result.metrics.getConfidenceScore()));
        System.out.println("  성공률: " + String.format("%.1f%%", result.metrics.getSuccessRate()));
        System.out.println();
    }

    /**
     * Test 2: 패턴 채우기
     */
    private static void testPatternFilling() {
        System.out.println("🎨 Test 2: 패턴 채우기");
        System.out.println(repeatStr("─", 50));

        OfflineSimulationEngine engine = new OfflineSimulationEngine();
        engine.startSimulation("test_patterns");

        // 혼합 패턴 채우기
        engine.executeCommand("/bp fill 50%stone,30%dirt,20%grass_block");

        OfflineSimulationEngine.SimulationResult result = engine.endSimulation();

        System.out.println("✅ 패턴 채우기 완료");
        System.out.println("  총 블록 배치: " + result.totalBlocks);
        System.out.println("  블록 구성: " + result.blockComposition);
        System.out.println();
    }

    /**
     * Test 3: 메트릭 수집
     */
    private static void testMetricsCollection() {
        System.out.println("📊 Test 3: 성능 메트릭 수집");
        System.out.println(repeatStr("─", 50));

        OfflineSimulationEngine engine = new OfflineSimulationEngine();
        engine.startSimulation("test_metrics");

        // 여러 명령어 실행
        List<String> commands = Arrays.asList(
            "/bp shape sphere stone 15",
            "/bp shape cylinder stone_bricks 8 20",
            "/bp fill 60%stone,40%cobblestone",
            "/bp wand",
            "/bp mirror x"
        );

        engine.executeCommands(commands);

        OfflineSimulationEngine.SimulationResult result = engine.endSimulation();

        System.out.println("✅ 메트릭 수집 완료");
        System.out.println(result.metrics.generateReport());
        System.out.println();
    }

    /**
     * Test 4: 복잡한 시뮬레이션
     */
    private static void testComplexSimulation() {
        System.out.println("🏰 Test 4: 복잡한 건축 시뮬레이션");
        System.out.println(repeatStr("─", 50));

        OfflineSimulationEngine engine = new OfflineSimulationEngine();
        engine.startSimulation("medieval_castle");

        // 중세 성 건설 시뮬레이션
        List<String> castleCommands = Arrays.asList(
            // 기초 벽
            "/bp shape box cobblestone 50 5 50",
            // 메인 타워
            "/bp shape cylinder stone_bricks 10 30",
            // 모서리 타워
            "/bp shape cylinder stone_bricks 8 25",
            // 성벽
            "/bp shape wall stone_bricks 50 4",
            // 패턴 장식
            "/bp fill 70%stone_bricks,30%stone"
        );

        engine.executeCommands(castleCommands);

        OfflineSimulationEngine.SimulationResult result = engine.endSimulation();

        System.out.println("✅ 중세 성 시뮬레이션 완료");
        System.out.println("  총 블록 배치: " + result.totalBlocks);
        System.out.println("  예상 구성: " + result.blockComposition);
        System.out.println("  대칭성: " + String.format("%.1f", result.metrics.getSymmetryScore()));
        System.out.println("  스타일 일치: " + String.format("%.1f", result.metrics.getStyleConsistency()));
        System.out.println("  최종 신뢰도: " + String.format("%.1f/100", result.metrics.getConfidenceScore()));
        System.out.println();

        // 성능 분석
        System.out.println("⚡ 성능 분석");
        System.out.println("  초당 블록 배치 속도: " + String.format("%.0f blocks/s", result.metrics.getBlocksPerSecond()));
        System.out.println("  총 소요 시간: " + String.format("%.3f초", result.metrics.getElapsedTime() / 1000.0));
        System.out.println("  총 작업 수: " + result.metrics.getTotalOperations());
        System.out.println("  평균 작업 시간: " + String.format("%.2fms", result.metrics.getAverageOperationTime()));

        System.out.println("\n🐢 느린 작업 분석");
        for (Map.Entry<String, Long> entry : result.metrics.getTopSlowOperations(3)) {
            System.out.println("  " + entry.getKey() + ": " + String.format("%.2fms", (double)entry.getValue()));
        }
        System.out.println();
    }
}


