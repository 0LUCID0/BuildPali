package dev.buildpali.ai.logic.execution;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * 병렬 요청 처리 및 부하 관리
 */
public final class ParallelExecutor {

    private volatile ExecutorService executor;
    private volatile int maxConcurrent;
    private final AtomicInteger activeRequests = new AtomicInteger(0);
    private final BlockingQueue<AiTask> taskQueue;
    private final List<ExecutionResult> completedTasks = Collections.synchronizedList(new ArrayList<>());

    /**
     * 실행할 AI 작업
     */
    public static class AiTask {
        public final String taskId;
        public final String buildStyle;
        public final String userRequest;
        public final long submittedTime;
        public volatile ExecutionState state = ExecutionState.QUEUED;

        public AiTask(String taskId, String buildStyle, String userRequest) {
            this.taskId = taskId;
            this.buildStyle = buildStyle;
            this.userRequest = userRequest;
            this.submittedTime = System.currentTimeMillis();
        }

        enum ExecutionState {
            QUEUED, RUNNING, COMPLETED, FAILED, CACHED
        }
    }

    /**
     * 실행 결과
     */
    public static class ExecutionResult {
        public final AiTask task;
        public final long startTime;
        public final long endTime;
        public final int qualityScore;
        public final String result;
        public final String errorMessage;
        public final boolean fromCache;

        public ExecutionResult(AiTask task, long startTime, long endTime, int qualityScore,
                             String result, String errorMessage, boolean fromCache) {
            this.task = task;
            this.startTime = startTime;
            this.endTime = endTime;
            this.qualityScore = qualityScore;
            this.result = result;
            this.errorMessage = errorMessage;
            this.fromCache = fromCache;
        }

        public long getExecutionTime() {
            return endTime - startTime;
        }
    }

    public ParallelExecutor(int maxConcurrent) {
        this.maxConcurrent = maxConcurrent;
        this.executor = Executors.newFixedThreadPool(maxConcurrent);
        this.taskQueue = new LinkedBlockingQueue<>();
    }

    /**
     * 동적으로 워커 풀 크기를 변경합니다.
     */
    public synchronized void resizePool(int newSize) {
        if (newSize <= 0) throw new IllegalArgumentException("newSize must be >= 1");
        if (newSize == this.maxConcurrent) return;

        ExecutorService old = this.executor;
        this.maxConcurrent = newSize;
        this.executor = Executors.newFixedThreadPool(newSize);

        if (old != null) {
            old.shutdown();
        }
    }

    /**
     * 작업 제출
     */
    public Future<ExecutionResult> submitTask(AiTask task) throws InterruptedException {
        taskQueue.put(task);

        // 로컬 복사본 사용 (resize 발생 대비)
        ExecutorService currentExecutor = this.executor;
        return currentExecutor.submit(() -> {
            taskQueue.remove(task); // 실행이 시작되면 대기 큐에서 제거하여 큐 사이즈를 정확하게 정규화
            activeRequests.incrementAndGet();
            task.state = AiTask.ExecutionState.RUNNING;

            try {
                long startTime = System.currentTimeMillis();
                // 실제 AI 실행 (여기서는 placeholder)
                // String result = runAi(task.userRequest);
                String result = "[Execution: " + task.userRequest + "]";
                long endTime = System.currentTimeMillis();

                ExecutionResult execResult = new ExecutionResult(
                    task, startTime, endTime, 75, result, null, false
                );

                task.state = AiTask.ExecutionState.COMPLETED;
                completedTasks.add(execResult);
                return execResult;
            } catch (Exception e) {
                task.state = AiTask.ExecutionState.FAILED;
                ExecutionResult execResult = new ExecutionResult(
                    task, System.currentTimeMillis(), System.currentTimeMillis(), 0,
                    null, e.getMessage(), false
                );
                completedTasks.add(execResult);
                return execResult;
            } finally {
                activeRequests.decrementAndGet();
            }
        });
    }

    /**
     * 배치 작업 제출
     */
    public List<Future<ExecutionResult>> submitBatch(List<AiTask> tasks) throws InterruptedException {
        List<Future<ExecutionResult>> futures = new ArrayList<>();
        for (AiTask task : tasks) {
            futures.add(submitTask(task));
        }
        return futures;
    }

    /**
     * 모든 작업 완료 대기
     */
    public void waitForCompletion(long timeoutSeconds) throws InterruptedException {
        executor.shutdown();
        if (!executor.awaitTermination(timeoutSeconds, TimeUnit.SECONDS)) {
            executor.shutdownNow();
        }
    }

    /**
     * 현재 상태
     */
    public String getStatus() {
        return String.format(
            "Parallel Processing Status:\n" +
            "  • Active tasks: %d/%d\n" +
            "  • Pending: %d\n" +
            "  • Completed: %d",
            activeRequests.get(),
            maxConcurrent,
            taskQueue.size(),
            completedTasks.size()
        );
    }

    /**
     * 스타일별 처리 성공률
     */
    public Map<String, Double> getSuccessRateByStyle() {
        Map<String, Integer> successCount = new HashMap<>();
        Map<String, Integer> totalCount = new HashMap<>();

        for (ExecutionResult result : completedTasks) {
            String style = result.task.buildStyle;
            totalCount.put(style, totalCount.getOrDefault(style, 0) + 1);
            if (result.errorMessage == null && result.qualityScore >= 50) {
                successCount.put(style, successCount.getOrDefault(style, 0) + 1);
            }
        }

        Map<String, Double> rates = new HashMap<>();
        for (String style : totalCount.keySet()) {
            double rate = (100.0 * successCount.getOrDefault(style, 0)) / totalCount.get(style);
            rates.put(style, rate);
        }
        return rates;
    }

    /**
     * 평균 처리 시간 (스타일별)
     */
    public Map<String, Long> getAverageExecutionTimeByStyle() {
        Map<String, Long> avgTimes = new HashMap<>();
        Map<String, Long> totalTimes = new HashMap<>();
        Map<String, Integer> counts = new HashMap<>();

        for (ExecutionResult result : completedTasks) {
            String style = result.task.buildStyle;
            long execTime = result.getExecutionTime();

            totalTimes.put(style, totalTimes.getOrDefault(style, 0L) + execTime);
            counts.put(style, counts.getOrDefault(style, 0) + 1);
        }

        for (String style : totalTimes.keySet()) {
            avgTimes.put(style, totalTimes.get(style) / counts.get(style));
        }
        return avgTimes;
    }

    /**
     * 일일 요약 통계
     */
    public String getDailySummary() {
        long now = System.currentTimeMillis();
        long dayAgo = now - (24 * 60 * 60 * 1000);

        List<ExecutionResult> todayResults = completedTasks.stream()
            .filter(r -> r.startTime >= dayAgo)
            .collect(Collectors.toList());

        if (todayResults.isEmpty()) {
            return "No tasks completed today";
        }

        double avgQuality = todayResults.stream()
            .mapToInt(r -> r.qualityScore)
            .average()
            .orElse(0);

        int failureCount = (int) todayResults.stream()
            .filter(r -> r.errorMessage != null)
            .count();

        return String.format(
            "📊 Today's Summary (%d tasks):\n" +
            "  • Avg quality: %.1f/100\n" +
            "  • Failures: %d\n" +
            "  • Success rate: %.1f%%\n" +
            "  • Avg time: %dms",
            todayResults.size(),
            avgQuality,
            failureCount,
            100.0 * (todayResults.size() - failureCount) / todayResults.size(),
            todayResults.stream().mapToLong(ExecutionResult::getExecutionTime).average().orElse(0)
        );
    }

    /**
     * 주간 통계
     */
    public String getWeeklySummary() {
        long now = System.currentTimeMillis();
        long weekAgo = now - (7 * 24 * 60 * 60 * 1000);

        List<ExecutionResult> weekResults = completedTasks.stream()
            .filter(r -> r.startTime >= weekAgo)
            .collect(Collectors.toList());

        if (weekResults.isEmpty()) {
            return "No tasks completed this week";
        }

        Map<String, Double> styleRates = new HashMap<>();
        Map<String, Integer> styleCounts = new HashMap<>();

        for (ExecutionResult r : weekResults) {
            String style = r.task.buildStyle;
            styleCounts.put(style, styleCounts.getOrDefault(style, 0) + 1);
            if (r.errorMessage == null) {
                styleRates.put(style, styleRates.getOrDefault(style, 0.0) + r.qualityScore);
            }
        }

        StringBuilder report = new StringBuilder();
        report.append(String.format("📈 Weekly Summary (%d tasks):\n", weekResults.size()));

        for (String style : styleCounts.keySet()) {
            int count = styleCounts.get(style);
            double avgQuality = styleRates.getOrDefault(style, 0.0) / count;
            report.append(String.format("  • %s: %d (avg %.1f)\n", style, count, avgQuality));
        }

        return report.toString();
    }
}
