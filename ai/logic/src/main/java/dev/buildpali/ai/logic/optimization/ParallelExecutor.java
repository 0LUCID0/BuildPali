package dev.buildpali.ai.logic.optimization;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * 병렬 실행 엔진 (강화 버전)
 *
 * 8개 워커로 병렬 처리를 극대화합니다.
 */
public class ParallelExecutor {

    private final ExecutorService executor;
    private final int workerCount;
    private final AtomicInteger activeTaskCount;
    private final ThreadLocal<Long> taskStartTime;

    public ParallelExecutor(int workerCount) {
        this.workerCount = workerCount;
        this.executor = Executors.newFixedThreadPool(workerCount, r -> {
            Thread t = new Thread(r, "AI-Worker-" + workerCount);
            t.setDaemon(false);
            return t;
        });
        this.activeTaskCount = new AtomicInteger(0);
        this.taskStartTime = new ThreadLocal<>();
    }

    /**
     * 작업 실행
     */
    public <T> Future<T> submit(Callable<T> task) {
        activeTaskCount.incrementAndGet();
        return executor.submit(() -> {
            try {
                taskStartTime.set(System.currentTimeMillis());
                return task.call();
            } finally {
                activeTaskCount.decrementAndGet();
                taskStartTime.remove();
            }
        });
    }

    /**
     * 병렬 맵-리듀스
     */
    public <T, R> List<R> parallelMap(List<T> items, Transformation<T, R> transform) {
        List<Future<R>> futures = new ArrayList<>();

        for (T item : items) {
            Future<R> future = submit(() -> transform.apply(item));
            futures.add(future);
        }

        return futures.stream()
            .map(this::getFutureResult)
            .collect(Collectors.toList());
    }

    /**
     * 배치 처리
     */
    public <T> List<List<T>> parallelBatch(List<T> items, int batchSize, BatchProcessor<T> processor) {
        int totalBatches = (int) Math.ceil((double) items.size() / batchSize);
        List<Future<List<T>>> futures = new ArrayList<>();

        for (int i = 0; i < totalBatches; i++) {
            final int batchStart = i * batchSize;
            final int batchEnd = Math.min(batchStart + batchSize, items.size());

            Future<List<T>> future = submit(() -> {
                List<T> batch = items.subList(batchStart, batchEnd);
                return processor.process(batch);
            });
            futures.add(future);
        }

        return futures.stream()
            .map(this::getFutureResult)
            .collect(Collectors.toList());
    }

    /**
     * Future 결과 추출
     */
    private <T> T getFutureResult(Future<T> future) {
        try {
            return future.get(30, TimeUnit.SECONDS);
        } catch (TimeoutException | InterruptedException | ExecutionException e) {
            throw new RuntimeException("Task failed", e);
        }
    }

    /**
     * 활성 작업 수
     */
    public int getActiveTaskCount() {
        return activeTaskCount.get();
    }

    /**
     * 워커 활용도 (%)
     */
    public double getUtilization() {
        return (double) activeTaskCount.get() / workerCount * 100;
    }

    /**
     * 종료
     */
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

    /**
     * 변환 함수 인터페이스
     */
    @FunctionalInterface
    public interface Transformation<T, R> {
        R apply(T item) throws Exception;
    }

    /**
     * 배치 처리 인터페이스
     */
    @FunctionalInterface
    public interface BatchProcessor<T> {
        List<T> process(List<T> batch) throws Exception;
    }
}

