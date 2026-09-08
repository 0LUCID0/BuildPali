package dev.buildpali.ai.logic.simulation;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * 대시보드 테스트
 */
public class AiDashboardTest {

    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== Real-time Dashboard (Day 3) ===\n");

        testDashboard();
    }

    /**
     * 대시보드 테스트
     */
    private static void testDashboard() throws InterruptedException {
        AiDashboard dashboard = new AiDashboard();

        System.out.println("📊 Initializing dashboard and collecting data...");
        System.out.println();

        // 테스트 데이터 생성
        generateTestData(dashboard);

        // 대시보드 렌더링
        System.out.println(dashboard.render());

        // 통계 출력
        System.out.println("\n📈 Statistics Summary");
        Map<String, Object> stats = dashboard.getStatistics();
        stats.forEach((k, v) -> System.out.println("  " + k + ": " + v));
    }

    /**
     * 테스트 데이터 생성
     */
    private static void generateTestData(AiDashboard dashboard) {
        // 시뮬레이션 실행
        OfflineSimulationEngine engine = new OfflineSimulationEngine();

        String[] styles = {"MEDIEVAL", "MODERN", "RUSTIC", "NATURAL", "JAPANESE"};
        String[] commands = {
            "/bp shape sphere stone 15",
            "/bp shape cylinder oak_log 10 30",
            "/bp fill 60%stone,40%dirt",
            "/bp shape box iron_block 10 10 10",
            "/bp wand"
        };

        // 여러 시뮬레이션 실행
        for (int i = 0; i < 20; i++) {
            engine.startSimulation("test_" + i);

            // 랜덤하게 명령어 선택
            int cmdCount = new Random().nextInt(3) + 2;
            for (int j = 0; j < cmdCount; j++) {
                engine.executeCommand(commands[new Random().nextInt(commands.length)]);
            }

            OfflineSimulationEngine.SimulationResult result = engine.endSimulation();

            // 스냅샷 생성
            String style = styles[new Random().nextInt(styles.length)];
            Map<String, Integer> topStyles = new HashMap<>();
            topStyles.put(style, new Random().nextInt(10) + 1);

            AiDashboard.PerformanceSnapshot snapshot = new AiDashboard.PerformanceSnapshot(
                System.currentTimeMillis(),
                result.metrics.getConfidenceScore(),
                result.metrics.getSuccessRate(),
                result.totalBlocks,
                result.metrics.getAverageOperationTime(),
                topStyles,
                result.metrics.getExecutedCommands()
            );

            dashboard.recordSnapshot(snapshot);
        }
    }
}


