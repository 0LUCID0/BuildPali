package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 비동기 배치 작업을 관리하는 BatchQueue 구현체.
 * 우선순위, 스로틀링, 취소 기능을 지원한다.
 */
public class BatchQueueImpl implements BatchQueue {

    // ==================== 상수 ====================
    private static final int MICRO_BATCH_SIZE = 8192;  // 4096에서 증가 - 배치 오버헤드 감소
    private static final int MIN_BATCH_SIZE = 2048;    // 1024에서 증가
    private static final long SAFETY_CUTOFF_NANOS = 45L * 1_000_000L;
    private static final long PROGRESS_UPDATE_INTERVAL_MS = 200L;
    // Fallback blocks-per-second used when no measurements are available
    private static final long FALLBACK_BPS = 50_000L;
    private static final double EMA_ALPHA = 0.25;
    private static final int WARMUP_TICKS = 3;
    private static final Pattern UUID_PATTERN = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    // ==================== 필드 ====================
    private final Scheduler scheduler;
    private final WorldAccess worldAccess;
    private final BlockingQueue<QueuedBatch> queue = new LinkedBlockingQueue<>();
    private final Map<String, QueuedBatch> activeBatches = new ConcurrentHashMap<>();
    private final Map<String, SourceStats> sourceStats = new ConcurrentHashMap<>();
    private final AtomicInteger activeCount = new AtomicInteger(0);
    // Worker synchronization to avoid busy-waiting when concurrency limit reached
    private final Object workerLock = new Object();
    private final AtomicInteger maxConcurrent = new AtomicInteger(4);
    private final AtomicInteger msBudgetPerTick = new AtomicInteger(25);
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final Thread workerThread;

    // Rate limit in blocks-per-second (0 = paused/unlimited behavior controlled elsewhere)
    private volatile int rateLimitBps = Integer.MAX_VALUE;

    // Global running average in blocks-per-second (BPS)
    private static final AtomicLong globalAverageBps = new AtomicLong(0);
    private static final AtomicLong globalSampleCount = new AtomicLong(0);

    // ==================== 생성자 ====================
    public BatchQueueImpl(Scheduler scheduler, WorldAccess worldAccess) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.worldAccess = Objects.requireNonNull(worldAccess, "worldAccess");
        this.workerThread = new Thread(this::processQueue, "BatchQueue-Worker");
        this.workerThread.setDaemon(true);
        this.workerThread.start();
        // Ensure shutdown is reachable (and called on JVM exit) to avoid unused-method warning and clean up worker
        try {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try { shutdown(); } catch (Throwable ignored) {}
            }));
        } catch (Throwable ignored) {}
    }

    // ==================== Public API ====================
    private static final Logger LOG = new Logger();

    @Override
    public CompletableFuture<BatchResult> submit(BatchOperation batch) {
        Objects.requireNonNull(batch, "batch");
        PackedBatchData packedData = packBatchData(batch);

        LOG.info("Submitting batch with ID: " + batch.getBatchId() + ", Total blocks: " + packedData.total);

        if (packedData.total <= MICRO_BATCH_SIZE) {
            return submitSingleBatch(batch, packedData);
        }
        return submitSplitBatches(batch, packedData);
    }

    @Override
    public int cancelAllForSource(String sourceId) {
        Objects.requireNonNull(sourceId, "sourceId");
        int cancelled = cancelQueuedBatches(sourceId, true);
        cancelled += cancelActiveBatches(sourceId, true);
        sourceStats.remove(sourceId);
        return cancelled;
    }

    @Override
    public int stopAllForSource(String sourceId) {
        Objects.requireNonNull(sourceId, "sourceId");
        int stopped = cancelQueuedBatches(sourceId, false);
        stopped += cancelActiveBatches(sourceId, false);
        sourceStats.remove(sourceId);
        return stopped;
    }

    @Override
    public boolean cancelBatch(String batchId) {
        Objects.requireNonNull(batchId, "batchId");

        for (QueuedBatch qb : queue) {
            if (qb.batch.getBatchId().equals(batchId)) {
                qb.batch.cancel();
                qb.complete(true, 0, 0, 0);
                return queue.remove(qb);
            }
        }

        QueuedBatch active = activeBatches.get(batchId);
        if (active != null) {
            active.batch.cancel();
            activeBatches.remove(batchId);
            activeCount.decrementAndGet();
            active.complete(true, 0, 0, 0);
            return true;
        }
        return false;
    }

    @Override
    public int getQueueSize() { return queue.size(); }

    @Override
    public int getActiveCount() { return activeCount.get(); }

    @Override
    public BatchStats getStatsForSource(String sourceId) {
        SourceStats stats = sourceStats.get(sourceId);
        return stats != null ? stats : EmptyBatchStats.INSTANCE;
    }

    @Override
    public void setMaxConcurrent(int max) {
        try {
            if (max <= 0) throw new IllegalArgumentException("maxConcurrent must be greater than 0.");
            maxConcurrent.set(max);
        } catch (IllegalArgumentException e) {
            LOG.error("Error setting max concurrent threads", e);
            throw e;
        }
    }

    @Override
    public void setRateLimit(int blocksPerSecond) {
        this.rateLimitBps = blocksPerSecond;
    }

    public void setMsBudgetPerTick(int budget) {
        if (budget < 1) {
            throw new IllegalArgumentException("Budget must be >= 1");
        }
        this.msBudgetPerTick.set(budget);
    }

    public void shutdown() {
        running.set(false);
        workerThread.interrupt();
    }

    // ==================== 블록 변경 Hook (서브클래스용) ====================
    protected void onBlockChange(String batchId, BlockPos3i pos, Block before, Block after) {
        LOG.debug("Block changed in batch: " + batchId + ", Position: " + pos + ", From: " + before + ", To: " + after);
    }

    // ==================== 내부 로직: 배치 패킹 ====================
    private PackedBatchData packBatchData(BatchOperation batch) {
        List<BatchOperation.BlockChange> changes = new ArrayList<>();
        batch.getBlockChanges().forEach(changes::add);

        int total = changes.size();
        long[] packedPositions = new long[total];
        int[] blockIds = new int[total];

        for (int i = 0; i < total; i++) {
            BatchOperation.BlockChange ch = changes.get(i);
            BlockPos3i pos = ch.getPosition();
            packedPositions[i] = dev.buildpali.core.logic.pos.PackedPos.pack(pos.getX(), pos.getY(), pos.getZ());
            blockIds[i] = dev.buildpali.core.logic.palette.GlobalBlockPalette.getOrCreateId(ch.getBlock());

            LOG.debug("Packed block at position: " + pos + ", Block ID: " + blockIds[i]);
        }
        return new PackedBatchData(packedPositions, blockIds, total);
    }

    private CompletableFuture<BatchResult> submitSingleBatch(BatchOperation batch, PackedBatchData data) {
        QueuedBatch qb = new QueuedBatch(batch, data.positions, data.blockIds);
        if (!queue.offer(qb)) throw new IllegalStateException("Failed to enqueue batch");
        updateSourceStats(batch.getSourceId(), batch.getBlockCount());
        return qb.future;
    }

    private CompletableFuture<BatchResult> submitSplitBatches(BatchOperation batch, PackedBatchData data) {
        List<CompletableFuture<BatchResult>> partFutures = new ArrayList<>();
        int partCount = (data.total + MICRO_BATCH_SIZE - 1) / MICRO_BATCH_SIZE;

        for (int part = 0; part < partCount; part++) {
            int start = part * MICRO_BATCH_SIZE;
            int end = Math.min(start + MICRO_BATCH_SIZE, data.total);
            int len = end - start;

            long[] partPos = new long[len];
            int[] partIds = new int[len];
            System.arraycopy(data.positions, start, partPos, 0, len);
            System.arraycopy(data.blockIds, start, partIds, 0, len);

            BatchOperation partOp = new ChunkedBatchOperation(batch, start, end);
            QueuedBatch qb = new QueuedBatch(partOp, partPos, partIds);
            if (!queue.offer(qb)) throw new IllegalStateException("Failed to enqueue split batch");
            updateSourceStats(batch.getSourceId(), len);
            partFutures.add(qb.future);
        }

        return aggregateFutures(batch.getBatchId(), partFutures);
    }

    private void updateSourceStats(String sourceId, int blockCount) {
        sourceStats.computeIfAbsent(sourceId, k -> new SourceStats())
                   .incrementQueued(blockCount);
    }

    private CompletableFuture<BatchResult> aggregateFutures(String batchId,
            List<CompletableFuture<BatchResult>> futures) {
        CompletableFuture<BatchResult> result = new CompletableFuture<>();
        CompletableFuture.allOf(futures.toArray(new CompletableFuture<?>[0]))
            .whenComplete((v, ex) -> {
                int success = 0, failure = 0;
                long time = 0;
                boolean cancelled = false;
                for (CompletableFuture<BatchResult> f : futures) {
                    try {
                        BatchResult r = f.get();
                        success += r.getSuccessCount();
                        failure += r.getFailureCount();
                        time += r.getProcessingTimeMs();
                        cancelled = cancelled || r.wasCancelled();
                    } catch (Exception e) {
                        cancelled = true;
                    }
                }
                result.complete(new BatchResultImpl(batchId, success, failure, time, cancelled));
            });
        return result;
    }

    // ==================== 내부 로직: 취소 처리 ====================
    private int cancelQueuedBatches(String sourceId, boolean markCancelled) {
        int count = 0;
        Iterator<QueuedBatch> it = queue.iterator();
        while (it.hasNext()) {
            QueuedBatch qb = it.next();
            if (qb.batch.getSourceId().equals(sourceId)) {
                qb.batch.cancel();
                qb.complete(markCancelled, 0, 0, 0);
                it.remove();
                count++;
            }
        }
        return count;
    }

    private int cancelActiveBatches(String sourceId, boolean markCancelled) {
        Queue<QueuedBatch> toRemove = new ArrayDeque<>();
        for (QueuedBatch qb : activeBatches.values()) {
            if (qb.batch.getSourceId().equals(sourceId)) {
                qb.batch.cancel();
                toRemove.add(qb);
            }
        }
        for (QueuedBatch qb : toRemove) {
            activeBatches.remove(qb.batch.getBatchId());
            activeCount.decrementAndGet();
            qb.complete(markCancelled, 0, 0, 0);
        }
        return toRemove.size();
    }

    // ==================== 워커 스레드 ====================
    private void processQueue() {
        while (running.get()) {
            try {
                // Respect max concurrency: wait if we already have max active batches
                if (activeCount.get() >= maxConcurrent.get()) {
                    synchronized (workerLock) {
                        try { workerLock.wait(20); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; }
                    }
                    continue;
                }

                QueuedBatch qb = queue.poll(50, TimeUnit.MILLISECONDS);
                if (qb == null) continue;
                if (qb.batch.isCancelled()) {
                    qb.complete(true, 0, 0, 0);
                    continue;
                }
                startBatchProcessing(qb);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                LOG.error("Error processing batch", e);
            }
        }
    }

    private void startBatchProcessing(QueuedBatch qb) {
        activeCount.incrementAndGet();
        activeBatches.put(qb.batch.getBatchId(), qb);

        SourceStats stats = sourceStats.get(qb.batch.getSourceId());
        if (stats != null) {
            stats.decrementQueued(qb.batch.getBlockCount());
            stats.incrementActive();
        }

        long startTime = System.currentTimeMillis();
        initProgressTracking(qb);

        scheduler.runSync(() -> {
            try {
                long deadline = System.nanoTime() + SAFETY_CUTOFF_NANOS;
                processBlocks(qb, 0, startTime, stats, new AtomicInteger(0), new AtomicInteger(0), deadline);
            } catch (Exception e) {
                finishBatch(qb, startTime, stats, 0, qb.size(), false);
            }
        });
    }

    private void initProgressTracking(QueuedBatch qb) {
        qb.progressStartMillis = System.currentTimeMillis();
        qb.lastDisplayMillis = 0L;
        qb.warmupTicks.set(0);
        qb.warmupDone = false;
        qb.ticksElapsed.set(0);
        qb.emaBps.set(0.0);
    }

    // ==================== 블록 처리 (통합된 메서드) ====================
    private void processBlocks(QueuedBatch qb, int startIndex, long batchStartTime,
                               SourceStats stats, AtomicInteger successCount,
                               AtomicInteger failureCount, long tickDeadline) {

        if (shouldAbortProcessing(qb, startIndex, batchStartTime, stats, successCount, failureCount)) {
            return;
        }

        if (isPaused()) {
            deferProcessing(qb, startIndex, batchStartTime, stats, successCount, failureCount);
            return;
        }

        if (System.nanoTime() > tickDeadline) {
            deferProcessing(qb, startIndex, batchStartTime, stats, successCount, failureCount);
            return;
        }

        qb.ticksElapsed.incrementAndGet();
        long startNano = System.nanoTime();
        long targetBudgetNanos = msBudgetPerTick.get() * 1_000_000L;

        int idx = startIndex;
        int total = qb.size();

        while (idx < total) {
            if (qb.batch.isCancelled()) {
                finishBatch(qb, batchStartTime, stats, successCount.get(), failureCount.get(), true);
                return;
            }

            int batchSize = calculateBatchSize(total - idx);
            int end = Math.min(idx + batchSize, total);

            processBlockRange(qb, idx, end, successCount, failureCount, stats);
            idx = end;

            updateProgressDisplay(qb, successCount.get() + failureCount.get());

            long elapsed = System.nanoTime() - startNano;
            if (elapsed >= targetBudgetNanos || System.nanoTime() >= tickDeadline || elapsed >= SAFETY_CUTOFF_NANOS) {
                deferProcessingAt(qb, idx, batchStartTime, stats, successCount, failureCount);
                return;
            }
        }

        finishBatch(qb, batchStartTime, stats, successCount.get(), failureCount.get(), false);
    }

    private boolean shouldAbortProcessing(QueuedBatch qb, int startIndex, long batchStartTime,
                                          SourceStats stats, AtomicInteger success, AtomicInteger failure) {
        if (qb.batch.isCancelled()) {
            finishBatch(qb, batchStartTime, stats, success.get(), failure.get(), true);
            return true;
        }
        if (startIndex >= qb.size()) {
            finishBatch(qb, batchStartTime, stats, success.get(), failure.get(), false);
            return true;
        }
        return false;
    }

    private boolean isPaused() {
        return rateLimitBps == 0;
    }

    private int calculateBatchSize(int remaining) {
        return remaining >= MICRO_BATCH_SIZE ? MICRO_BATCH_SIZE : Math.max(MIN_BATCH_SIZE, remaining);
    }

    private void processBlockRange(QueuedBatch qb, int start, int end,
                                   AtomicInteger success, AtomicInteger failure, SourceStats stats) {
        long[] positions = qb.packedPositions;
        int[] blockIds = qb.blockIds;

        if (positions == null || blockIds == null) {
            return;
        }

        String batchId = qb.batch.getBatchId();
        int successCount = 0;
        int failureCount = 0;

        for (int i = start; i < end; i++) {
            long packedPos = positions[i];
            int blockId = blockIds[i];

            try {
                // 좌표 언패킹은 한 번만 수행
                int x = dev.buildpali.core.logic.pos.PackedPos.unpackX(packedPos);
                int y = dev.buildpali.core.logic.pos.PackedPos.unpackY(packedPos);
                int z = dev.buildpali.core.logic.pos.PackedPos.unpackZ(packedPos);
                BlockPos3i pos = new BlockPos3i(x, y, z);

                // before 블록 캡처 (히스토리용)
                Block before = worldAccess.getBlock(pos);

                Block blockToPlace = dev.buildpali.core.logic.palette.GlobalBlockPalette.getBlock(blockId);
                if (blockToPlace != null) {
                    worldAccess.setBlock(pos, blockToPlace);
                } else {
                    worldAccess.setBlockPacked(packedPos, blockId);
                }

                Block after = dev.buildpali.core.logic.palette.GlobalBlockPalette.getBlock(blockId);

                // Verify placement in world (best-effort)
                try {
                    Block worldAfter = worldAccess.getBlock(pos);
                    String expectedId = blockToPlace != null ? blockToPlace.getId() : (after != null ? after.getId() : null);
                    if (worldAfter == null || expectedId == null || !expectedId.equals(worldAfter.getId())) {
                        if (successCount < 3) {
                            LOG.error("Block placement mismatch at " + pos + ". Expected=" + expectedId + ", Actual=" + (worldAfter == null ? "null" : worldAfter.getId()), null);
                        }
                    }
                } catch (Throwable ignored) {}

                // 히스토리 콜백
                onBlockChange(batchId, pos, before, after);

                successCount++;
            } catch (Exception e) {
                failureCount++;
            }
        }

        // 배치 단위로 카운터 업데이트 (atomic 호출 횟수 감소)
        success.addAndGet(successCount);
        failure.addAndGet(failureCount);
        if (stats != null && successCount > 0) {
            stats.addCompletedBatch(successCount);
        }
    }

    private void deferProcessing(QueuedBatch qb, int resumeIndex, long batchStartTime,
                                 SourceStats stats, AtomicInteger success, AtomicInteger failure) {
        deferProcessingAt(qb, resumeIndex, batchStartTime, stats, success, failure);
    }

    private void deferProcessingAt(QueuedBatch qb, int resumeIndex, long batchStartTime,
                                   SourceStats stats, AtomicInteger success, AtomicInteger failure) {
        scheduler.runLater(() -> {
            if (qb.batch.isCancelled()) {
                finishBatch(qb, batchStartTime, stats, success.get(), failure.get(), true);
                return;
            }
            long newDeadline = System.nanoTime() + SAFETY_CUTOFF_NANOS;
            processBlocks(qb, resumeIndex, batchStartTime, stats, success, failure, newDeadline);
        }, 1);
    }

    // ==================== 진행률 표시 ====================
    private void updateProgressDisplay(QueuedBatch qb, int processed) {
        long now = System.currentTimeMillis();
        if (now - qb.lastDisplayMillis < PROGRESS_UPDATE_INTERVAL_MS) return;

        qb.lastDisplayMillis = now;
        if (!qb.warmupDone && qb.ticksElapsed.get() >= WARMUP_TICKS) {
            qb.warmupDone = true;
        }

        int percent = qb.totalBlocks > 0 ? (int)((processed * 100L) / qb.totalBlocks) : 0;
        String msg = buildProgressMessage(qb, processed, percent);
        sendActionBar(msg);

        try {
            int speedBps = qb.warmupDone ? (int) Math.round(qb.emaBps.get()) : 0;
            updateScoreboardProgress(qb.batch.getSourceId(), qb.batch.getBatchId(),
                                     percent, processed, qb.totalBlocks, speedBps);
        } catch (Throwable ignored) {}
    }

    private String buildProgressMessage(QueuedBatch qb, int processed, int percent) {
        if (!qb.warmupDone) {
            return String.format("BuildPali: Initializing... (%d%%)", percent);
        }

        // Compute instant blocks-per-second using elapsed wall time since start
        long elapsedMs = Math.max(1L, System.currentTimeMillis() - qb.progressStartMillis);
        double instantBps = processed * 1000.0 / (double) elapsedMs;
        // update ema atomically using AtomicReference
        double prev = qb.emaBps.get();
        double next = prev <= 0 ? instantBps : prev * (1.0 - EMA_ALPHA) + instantBps * EMA_ALPHA;
        qb.emaBps.set(next);

        double remaining = Math.max(0, qb.totalBlocks - processed);
        double eta = next > 0 ? remaining / next : -1.0;

        return formatProgressMessage(percent, eta);
    }

    private String formatProgressMessage(int percent, double etaSeconds) {
        return String.format("BuildPali: %d%% (ETA: %s)", percent, formatEta(etaSeconds));
    }

    private String formatEta(double eta) {
        if (eta < 0) return "--s";
        if (eta < 1.0) return String.format("%.2fs", eta);
        return String.format("%.1fs", eta);
    }

    private void sendActionBar(String msg) {
        if (msg == null) return;
        try {
            java.lang.reflect.Method m = worldAccess.getClass().getMethod("sendActionBar", String.class);
            m.invoke(worldAccess, msg);
        } catch (Throwable ignored) {
            // Platform에서 지원하지 않으면 무시
        }
    }

    // ==================== 배치 완료 ====================
    private void finishBatch(QueuedBatch qb, long startTime, SourceStats stats,
                             int success, int failure, boolean cancelled) {
        if (stats != null) {
            stats.decrementActive();
            if (stats.getQueuedCount() == 0 && stats.getActiveCount() == 0) {
                sourceStats.remove(qb.batch.getSourceId());
            }
        }

        activeCount.decrementAndGet();
        activeBatches.remove(qb.batch.getBatchId());

        long processingTime = System.currentTimeMillis() - startTime;
        updateGlobalBps(success + failure, processingTime);
        qb.complete(cancelled, success, failure, processingTime);

        try {
            removeScoreboardJob(qb.batch.getSourceId(), qb.batch.getBatchId());
        } catch (Throwable ignored) {}
        // Notify worker thread that concurrency may have decreased
        synchronized (workerLock) {
            workerLock.notifyAll();
        }
    }

    private void updateGlobalBps(long processedBlocks, long processingTimeMs) {
        // observed blocks-per-second = processedBlocks / (processingTimeMs / 1000.0)
        long observedBps = processingTimeMs > 0 ? Math.round((processedBlocks * 1000.0) / (double) processingTimeMs) : 0L;

        while (true) {
            long samples = globalSampleCount.get();
            long currentAvg = globalAverageBps.get();
            long newSamples = samples + 1;
            long newAvg = (currentAvg * samples + observedBps) / newSamples;
            if (globalAverageBps.compareAndSet(currentAvg, newAvg)) {
                globalSampleCount.compareAndSet(samples, newSamples);
                break;
            }
        }
    }

    // ==================== 스코어보드 (Reflection) ====================
    private void updateScoreboardProgress(String playerId, String jobId, double progress,
                                          int completed, int total, int speedBps) {
        if (playerId == null || jobId == null) return;

        String effectivePlayerId = extractUuid(playerId);
        double eta = calculateEta(completed, total, speedBps);

        try {
            Object display = getProgressDisplay();
            if (display == null) return;

            invokeProgressUpdate(display, effectivePlayerId, jobId, progress, completed, total, eta);
        } catch (Exception ignored) {}
    }

    private String extractUuid(String playerId) {
        if (playerId == null) return null;
        Matcher m = UUID_PATTERN.matcher(playerId);
        return m.find() ? m.group(0) : playerId;
    }

    private double calculateEta(int completed, int total, int speedBps) {
        if (total <= 0) return -1.0;
        double speed = speedBps > 0 ? speedBps : globalAverageBps.get();
        if (speed <= 0) return -1.0;
        long remaining = Math.max(0, total - completed);
        return remaining / Math.max(1.0, speed);
    }

    private Object getProgressDisplay() throws Exception {
        Class<?> modClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
        return modClass.getMethod("getProgressDisplay").invoke(null);
    }

    private void invokeProgressUpdate(Object display, String playerId, String jobId,
                                       double progress, int completed, int total, double eta) {
        try {
            java.lang.reflect.Method m = display.getClass().getMethod(
                    "updateJob", String.class, String.class, double.class, int.class, int.class, int.class);
            m.invoke(display, playerId, jobId, progress, completed, total, 0);
        } catch (Exception ignored) {}

        if (eta >= 0) {
            tryUpdateEta(display, playerId, jobId, progress, eta);
        }
    }

    private void tryUpdateEta(Object display, String playerId, String jobId, double progress, double eta) {
        String msg = formatProgressMessage((int) Math.round(progress), eta);

        try {
            java.lang.reflect.Method m = display.getClass().getMethod(
                    "updateJobMessage", String.class, String.class, String.class);
            m.invoke(display, playerId, jobId, msg);
        } catch (Exception ignored) {}
    }

    private void removeScoreboardJob(String playerId, String jobId) {
        if (playerId == null || jobId == null) return;
        try {
            Object display = getProgressDisplay();
            if (display == null) return;
            java.lang.reflect.Method m = display.getClass().getMethod("removeJob", String.class, String.class);
            m.invoke(display, playerId, jobId);
        } catch (Exception ignored) {}
    }

    // ==================== 내부 데이터 클래스 ====================
    private static class PackedBatchData {
        final long[] positions;
        final int[] blockIds;
        final int total;

        PackedBatchData(long[] positions, int[] blockIds, int total) {
            this.positions = positions;
            this.blockIds = blockIds;
            this.total = total;
        }
    }

    private static class QueuedBatch {
        final BatchOperation batch;
        final CompletableFuture<BatchResult> future;
        final long[] packedPositions;
        final int[] blockIds;
        final int totalBlocks;
        final AtomicInteger warmupTicks = new AtomicInteger(0);
        final AtomicInteger ticksElapsed = new AtomicInteger(0);
        volatile long progressStartMillis = 0L;
        volatile long lastDisplayMillis = 0L;
        volatile boolean warmupDone = false;
        final AtomicReference<Double> emaBps = new AtomicReference<>(0.0);

        QueuedBatch(BatchOperation batch, long[] positions, int[] blockIds) {
            this.batch = batch;
            this.future = new CompletableFuture<>();
            this.packedPositions = positions;
            this.blockIds = blockIds;
            this.totalBlocks = positions != null ? positions.length : 0;
        }

        int size() { return packedPositions != null ? packedPositions.length : 0; }

        void complete(boolean cancelled, int success, int failure, long time) {
            future.complete(new BatchResultImpl(batch.getBatchId(), success, failure, time, cancelled));
        }
    }

    private static class BatchResultImpl implements BatchResult {
        private final String batchId;
        private final int successCount;
        private final int failureCount;
        private final long processingTimeMs;
        private final boolean cancelled;

        BatchResultImpl(String batchId, int success, int failure, long time, boolean cancelled) {
            this.batchId = batchId;
            this.successCount = success;
            this.failureCount = failure;
            this.processingTimeMs = time;
            this.cancelled = cancelled;
        }

        @Override public String getBatchId() { return batchId; }
        @Override public int getSuccessCount() { return successCount; }
        @Override public int getFailureCount() { return failureCount; }
        @Override public long getProcessingTimeMs() { return processingTimeMs; }
        @Override public boolean wasCancelled() { return cancelled; }
    }

    private static class SourceStats implements BatchStats {
        private final AtomicInteger queuedCount = new AtomicInteger(0);
        private final AtomicInteger activeCount = new AtomicInteger(0);
        private final AtomicInteger totalBlocksQueued = new AtomicInteger(0);
        private final AtomicInteger completedBlocks = new AtomicInteger(0);
        private final AtomicInteger originalTotalBlocks = new AtomicInteger(0);
        private volatile long startTimeMs = 0;
        private volatile double measuredBlocksPerSecond = 0;

        void incrementQueued(int blockCount) {
            queuedCount.incrementAndGet();
            totalBlocksQueued.addAndGet(blockCount);
            originalTotalBlocks.addAndGet(blockCount);
            if (startTimeMs == 0) startTimeMs = System.currentTimeMillis();
        }

        void decrementQueued(int blockCount) {
            queuedCount.decrementAndGet();
            totalBlocksQueued.addAndGet(-blockCount);
        }

        void incrementActive() { activeCount.incrementAndGet(); }
        void decrementActive() { activeCount.decrementAndGet(); }

        void addCompletedBatch(int count) {
            completedBlocks.addAndGet(count);
            long elapsed = System.currentTimeMillis() - startTimeMs;
            if (elapsed > 500) {
                measuredBlocksPerSecond = (completedBlocks.get() * 1000.0) / elapsed;
            }
        }

        @Override public int getQueuedCount() { return queuedCount.get(); }
        @Override public int getActiveCount() { return activeCount.get(); }
        @Override public int getTotalBlocksQueued() { return totalBlocksQueued.get(); }
        @Override public int getCompletedBlocks() { return completedBlocks.get(); }
        @Override public int getOriginalTotalBlocks() { return originalTotalBlocks.get(); }

        @Override
        public double getEstimatedSecondsRemaining() {
            int remaining = totalBlocksQueued.get();
            if (remaining <= 0) return 0.0;
            if (measuredBlocksPerSecond > 100) return remaining / measuredBlocksPerSecond;
            long gAvg = globalAverageBps.get();
            if (gAvg > 0) return remaining / (double) gAvg;
            return remaining / (double) FALLBACK_BPS;
        }
    }

    private static class EmptyBatchStats implements BatchStats {
        static final EmptyBatchStats INSTANCE = new EmptyBatchStats();
        @Override public int getQueuedCount() { return 0; }
        @Override public int getActiveCount() { return 0; }
        @Override public int getTotalBlocksQueued() { return 0; }
        @Override public int getCompletedBlocks() { return 0; }
        @Override public int getOriginalTotalBlocks() { return 0; }
        @Override public double getEstimatedSecondsRemaining() { return 0.0; }
    }

    private static class Logger {
        private final boolean debugEnabled = Boolean.parseBoolean(System.getProperty("buildpali.debug", "false"));

        private void log(String level, String message) {
            System.out.println(level + ": " + message);
        }

        void debug(String message) {
            if (debugEnabled) {
                log("DEBUG", message);
            }
        }

        void info(String message) {
            log("INFO", message);
        }

        void error(String message, Throwable throwable) {
            System.err.println("ERROR: " + message);
            if (throwable != null) {
                throwable.printStackTrace(System.err);
            }
        }
    }

    private static class ChunkedBatchOperation implements BatchOperation {
        private final BatchOperation parent;
        private final int startIndex;
        private final int endIndex;

        ChunkedBatchOperation(BatchOperation parent, int start, int end) {
            this.parent = parent;
            this.startIndex = start;
            this.endIndex = end;
        }

        @Override public String getBatchId() { return parent.getBatchId() + "-" + startIndex; }
        @Override public String getSourceId() { return parent.getSourceId(); }
        @Override public int getPriority() { return parent.getPriority(); }
        @Override public int getBlockCount() { return Math.max(0, endIndex - startIndex); }
        @Override public Iterable<BlockChange> getBlockChanges() { return Collections.emptyList(); }
        @Override public void addBlockChange(BlockPos3i pos, Block block) {
            throw new UnsupportedOperationException();
        }
        @Override public void cancel() { parent.cancel(); }
        @Override public boolean isCancelled() { return parent.isCancelled(); }
    }
}
