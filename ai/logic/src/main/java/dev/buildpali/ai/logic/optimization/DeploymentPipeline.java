package dev.buildpali.ai.logic.optimization;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 자동 배포 파이프라인
 *
 * 코드 커밋 → 빌드 → 테스트 → 회귀검사 → A/B테스트 → 배포 (자동)
 */
public class DeploymentPipeline {

    /**
     * 배포 단계
     */
    public enum DeploymentStage {
        BUILD("빌드", 1),
        TEST("테스트", 2),
        REGRESSION_CHECK("회귀검사", 3),
        AB_TEST("A/B테스트", 4),
        CANARY("카나리배포", 5),
        FULL_DEPLOY("전체배포", 6),
        MONITORING("모니터링", 7);

        public final String displayName;
        public final int order;

        DeploymentStage(String displayName, int order) {
            this.displayName = displayName;
            this.order = order;
        }
    }

    /**
     * 배포 작업
     */
    public static class DeploymentJob {
        public final String jobId;
        public final String version;
        public final LocalDateTime startTime;
        public List<StageResult> stageResults;
        public DeploymentStatus status;

        public DeploymentJob(String version) {
            this.jobId = "deploy_" + UUID.randomUUID().toString().substring(0, 8);
            this.version = version;
            this.startTime = LocalDateTime.now();
            this.stageResults = new ArrayList<>();
            this.status = DeploymentStatus.PENDING;
        }
    }

    /**
     * 단계별 결과
     */
    public static class StageResult {
        public DeploymentStage stage;
        public StageStatus status;
        public long durationMs;
        public String message;
        public double successRate;

        public StageResult(DeploymentStage stage) {
            this.stage = stage;
            this.status = StageStatus.PENDING;
            this.durationMs = 0;
            this.successRate = 0;
        }
    }

    /**
     * 단계 상태
     */
    public enum StageStatus {
        PENDING("대기중"),
        RUNNING("실행중"),
        SUCCESS("성공"),
        FAILED("실패"),
        SKIPPED("건너뜀");

        public final String displayName;

        StageStatus(String displayName) {
            this.displayName = displayName;
        }
    }

    /**
     * 배포 상태
     */
    public enum DeploymentStatus {
        PENDING("대기중"),
        RUNNING("진행중"),
        SUCCESS("성공"),
        FAILED("실패"),
        ROLLED_BACK("롤백됨");

        public final String displayName;

        DeploymentStatus(String displayName) {
            this.displayName = displayName;
        }
    }

    private final List<DeploymentJob> jobHistory;
    private final ExecutorService executor;

    public DeploymentPipeline() {
        this.jobHistory = new CopyOnWriteArrayList<>();
        this.executor = Executors.newFixedThreadPool(2);
    }

    /**
     * 배포 실행
     */
    public DeploymentJob deploy(String version) {
        DeploymentJob job = new DeploymentJob(version);
        job.status = DeploymentStatus.RUNNING;

        System.out.println(String.format(
            "🚀 배포 시작: %s [%s]\n", version, job.jobId
        ));

        // 배포 단계 실행
        try {
            // 1. 빌드
            if (!runStage(job, DeploymentStage.BUILD)) {
                job.status = DeploymentStatus.FAILED;
                return job;
            }

            // 2. 테스트
            if (!runStage(job, DeploymentStage.TEST)) {
                job.status = DeploymentStatus.FAILED;
                return job;
            }

            // 3. 회귀 검사
            if (!runStage(job, DeploymentStage.REGRESSION_CHECK)) {
                job.status = DeploymentStatus.FAILED;
                return job;
            }

            // 4. A/B 테스트
            if (!runStage(job, DeploymentStage.AB_TEST)) {
                job.status = DeploymentStatus.FAILED;
                return job;
            }

            // 5. 카나리 배포
            if (!runStage(job, DeploymentStage.CANARY)) {
                job.status = DeploymentStatus.FAILED;
                return job;
            }

            // 6. 전체 배포
            if (!runStage(job, DeploymentStage.FULL_DEPLOY)) {
                job.status = DeploymentStatus.FAILED;
                return job;
            }

            // 7. 모니터링
            runStage(job, DeploymentStage.MONITORING);

            job.status = DeploymentStatus.SUCCESS;
            System.out.println("\n✅ 배포 성공!");

        } catch (Exception e) {
            job.status = DeploymentStatus.FAILED;
            System.err.println("❌ 배포 실패: " + e.getMessage());
        }

        jobHistory.add(job);
        return job;
    }

    /**
     * 단계 실행
     */
    private boolean runStage(DeploymentJob job, DeploymentStage stage) {
        StageResult result = new StageResult(stage);
        result.status = StageStatus.RUNNING;

        long startTime = System.currentTimeMillis();

        try {
            // 시뮬레이션된 단계 실행
            SimulatedStageResult stageResult = executeStageSimulation(stage);

            result.durationMs = System.currentTimeMillis() - startTime;
            result.successRate = stageResult.successRate;
            result.message = stageResult.message;

            if (stageResult.success) {
                result.status = StageStatus.SUCCESS;
                System.out.println(String.format(
                    "✅ %s: 성공 (%.1fs)",
                    stage.displayName,
                    result.durationMs / 1000.0
                ));
                return true;
            } else {
                result.status = StageStatus.FAILED;
                System.out.println(String.format(
                    "❌ %s: 실패 - %s",
                    stage.displayName,
                    result.message
                ));
                return false;
            }
        } catch (Exception e) {
            result.status = StageStatus.FAILED;
            result.message = e.getMessage();
            System.out.println(String.format(
                "❌ %s: 오류 - %s",
                stage.displayName,
                e.getMessage()
            ));
            return false;
        } finally {
            job.stageResults.add(result);
        }
    }

    /**
     * 단계 시뮬레이션
     */
    private SimulatedStageResult executeStageSimulation(DeploymentStage stage) throws Exception {
        switch (stage) {
            case BUILD:
                return new SimulatedStageResult(true, 0.99, "정상 빌드");
            case TEST:
                Thread.sleep(500);
                return new SimulatedStageResult(true, 0.95, "모든 테스트 통과");
            case REGRESSION_CHECK:
                Thread.sleep(500);
                return new SimulatedStageResult(true, 0.98, "회귀 없음");
            case AB_TEST:
                Thread.sleep(800);
                return new SimulatedStageResult(true, 0.96, "B가 5% 향상");
            case CANARY:
                Thread.sleep(300);
                return new SimulatedStageResult(true, 0.97, "5% 배포 성공");
            case FULL_DEPLOY:
                Thread.sleep(400);
                return new SimulatedStageResult(true, 0.99, "100% 배포 완료");
            case MONITORING:
                return new SimulatedStageResult(true, 1.0, "모니터링 중");
            default:
                return new SimulatedStageResult(false, 0, "알 수 없는 단계");
        }
    }

    /**
     * 단계 결과 (시뮬레이션)
     */
    private static class SimulatedStageResult {
        boolean success;
        double successRate;
        String message;

        SimulatedStageResult(boolean success, double rate, String msg) {
            this.success = success;
            this.successRate = rate;
            this.message = msg;
        }
    }

    /**
     * 배포 히스토리 조회
     */
    public List<DeploymentJob> getHistory() {
        return new ArrayList<>(jobHistory);
    }

    /**
     * 최근 배포 조회
     */
    public DeploymentJob getLatestDeployment() {
        return jobHistory.isEmpty() ? null : jobHistory.get(jobHistory.size() - 1);
    }

    /**
     * 배포 리포트
     */
    public String generateReport(DeploymentJob job) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("=== 배포 리포트 ===\n\n"));
        sb.append(String.format("버전: %s\n", job.version));
        sb.append(String.format("상태: %s\n", job.status.displayName));
        sb.append(String.format("시작: %s\n\n", job.startTime));

        sb.append("단계별 결과:\n");
        for (StageResult result : job.stageResults) {
            sb.append(String.format(
                "  %s: %s (%.1fs, 성공률: %.1f%%)\n",
                result.stage.displayName,
                result.status.displayName,
                result.durationMs / 1000.0,
                result.successRate * 100
            ));
        }

        long totalTime = job.stageResults.stream()
            .mapToLong(r -> r.durationMs)
            .sum();

        sb.append(String.format("\n총 소요시간: %.1f초\n", totalTime / 1000.0));

        return sb.toString();
    }

    /**
     * 종료
     */
    public void shutdown() {
        executor.shutdown();
    }
}

