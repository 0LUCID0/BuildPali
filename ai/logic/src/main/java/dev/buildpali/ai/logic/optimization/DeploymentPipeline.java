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

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-ai");

    /**
     * 배포 단계
     */
    public enum DeploymentStage {
        BUILD("Build", 1),
        TEST("Test", 2),
        REGRESSION_CHECK("RegressionCheck", 3),
        AB_TEST("A/BTest", 4),
        CANARY("CanaryDeploy", 5),
        FULL_DEPLOY("FullDeploy", 6),
        MONITORING("Monitoring", 7);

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
        PENDING("Waiting"),
        RUNNING("Running"),
        SUCCESS("Success"),
        FAILED("Failed"),
        SKIPPED("Skipped");

        public final String displayName;

        StageStatus(String displayName) {
            this.displayName = displayName;
        }
    }

    /**
     * 배포 상태
     */
    public enum DeploymentStatus {
        PENDING("Waiting"),
        RUNNING("InProgress"),
        SUCCESS("Success"),
        FAILED("Failed"),
        ROLLED_BACK("RolledBack");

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

        LOG.info("{}", String.format(
            "🚀 Deployment starting: %s [%s]\n", version, job.jobId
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
            LOG.info("\n✅ Deployment successful!");

        } catch (Exception e) {
            job.status = DeploymentStatus.FAILED;
            LOG.error("Deployment failed", e);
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
                LOG.info("{}", String.format(
                    "✅ %s: Success (%.1fs)",
                    stage.displayName,
                    result.durationMs / 1000.0
                ));
                return true;
            } else {
                result.status = StageStatus.FAILED;
                LOG.info("{}", String.format(
                    "❌ %s: Failed - %s",
                    stage.displayName,
                    result.message
                ));
                return false;
            }
        } catch (Exception e) {
            result.status = StageStatus.FAILED;
            result.message = e.getMessage();
            LOG.info("{}", String.format(
                "❌ %s: Error - %s",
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
                return new SimulatedStageResult(true, 0.99, "Successful build");
            case TEST:
                Thread.sleep(500);
                return new SimulatedStageResult(true, 0.95, "All tests passed");
            case REGRESSION_CHECK:
                Thread.sleep(500);
                return new SimulatedStageResult(true, 0.98, "No regression");
            case AB_TEST:
                Thread.sleep(800);
                return new SimulatedStageResult(true, 0.96, "B improved by 5%");
            case CANARY:
                Thread.sleep(300);
                return new SimulatedStageResult(true, 0.97, "5% canary deployment successful");
            case FULL_DEPLOY:
                Thread.sleep(400);
                return new SimulatedStageResult(true, 0.99, "100% deployment complete");
            case MONITORING:
                return new SimulatedStageResult(true, 1.0, "Monitoring");
            default:
                return new SimulatedStageResult(false, 0, "Unknown stage");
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
        sb.append(String.format("=== Deployment Report ===\n\n"));
        sb.append(String.format("Version: %s\n", job.version));
        sb.append(String.format("Status: %s\n", job.status.displayName));
        sb.append(String.format("Started: %s\n\n", job.startTime));

        sb.append("Stage results:\n");
        for (StageResult result : job.stageResults) {
            sb.append(String.format(
                "  %s: %s (%.1fs, success rate: %.1f%%)\n",
                result.stage.displayName,
                result.status.displayName,
                result.durationMs / 1000.0,
                result.successRate * 100
            ));
        }

        long totalTime = job.stageResults.stream()
            .mapToLong(r -> r.durationMs)
            .sum();

        sb.append(String.format("\nTotal time: %.1fs\n", totalTime / 1000.0));

        return sb.toString();
    }

    /**
     * 종료
     */
    public void shutdown() {
        executor.shutdown();
    }
}

