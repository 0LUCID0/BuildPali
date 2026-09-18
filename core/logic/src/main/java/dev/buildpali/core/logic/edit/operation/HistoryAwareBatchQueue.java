package dev.buildpali.core.logic.edit.operation;
import dev.buildpali.api.concurrency.Scheduler;


import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.history.ChangeSetImpl;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 히스토리 추적 기능을 제공하는 BatchQueue 확장 클래스.
 * 블록 변경 사항을 자동으로 기록하여 undo/redo 기능을 지원한다.
 *
 * 변경 사항은 배치 단위가 아닌 소스(명령어) 단위로 추적된다.
 * 이를 통해 취소 시 해당 명령어의 모든 변경 사항을 되돌릴 수 있다.
 */
public class HistoryAwareBatchQueue extends BatchQueueImpl {

    private final HistoryService historyService;
    private final WorldAccess worldAccess;
    private final Map<String, SourceChangeTracker> sourceTrackers = new ConcurrentHashMap<>();
    private final Map<String, Integer> lastStoppedBlockCounts = new ConcurrentHashMap<>();
    private final boolean historyEnabled;

    public HistoryAwareBatchQueue(
            Scheduler scheduler,
            WorldAccess worldAccess,
            HistoryService historyService,
            boolean historyEnabled) {
        super(scheduler, worldAccess);
        this.worldAccess = worldAccess;
        this.historyService = Objects.requireNonNull(historyService, "historyService");
        this.historyEnabled = historyEnabled;
    }

    @Override
    public CompletableFuture<BatchResult> submit(BatchOperation batch) {
        if (!historyEnabled) {
            return super.submit(batch);
        }

        String sourceId = batch.getSourceId();
        System.out.println("[HISTORY DEBUG] Batch submitted: batchId=" + batch.getBatchId() +
                         ", sourceId=" + sourceId);

        SourceChangeTracker tracker = sourceTrackers.computeIfAbsent(
            sourceId, k -> new SourceChangeTracker(sourceId));
        tracker.registerBatch(batch.getBatchId());
        System.out.println("[HISTORY DEBUG] Batch registered, total batches for " + sourceId + ": " + tracker.registeredBatches.size());

        return super.submit(batch).thenApply(result -> {
            System.out.println("[HISTORY DEBUG] Batch completed: batchId=" + batch.getBatchId() +
                             ", cancelled=" + result.wasCancelled());
            tracker.completeBatch(batch.getBatchId(), result.wasCancelled());
            if (tracker.isAllComplete()) {
                System.out.println("[HISTORY DEBUG] All batches complete after batch completion, processing tracker");
                processCompletedTracker(sourceId, tracker);
            }
            return result;
        });
    }

    @Override
    public int cancelAllForSource(String sourceId) {
        if (!historyEnabled) {
            return super.cancelAllForSource(sourceId);
        }

        revertAndRemoveTracker(sourceId);
        return super.cancelAllForSource(sourceId);
    }

    @Override
    public int stopAllForSource(String sourceId) {
        if (!historyEnabled) {
            return super.stopAllForSource(sourceId);
        }

        int blocksChanged = saveAndRemoveTracker(sourceId);
        lastStoppedBlockCounts.put(sourceId, blocksChanged);
        return super.stopAllForSource(sourceId);
    }

    /**
     * 마지막 stop 호출 시 변경된 블록 수를 반환한다.
     */
    public int getLastStoppedBlockCount(String sourceId) {
        return lastStoppedBlockCounts.getOrDefault(sourceId, 0);
    }

    /**
     * 마지막 stop 블록 수 캐시를 제거한다.
     */
    public void clearLastStoppedBlockCount(String sourceId) {
        lastStoppedBlockCounts.remove(sourceId);
    }

    /**
     * 모든 배치가 등록되었음을 표시한다.
     * 완료 추적 전에 모든 배치 제출 후 호출해야 한다.
     */
    public void markRegistrationComplete(String sourceId) {
        SourceChangeTracker tracker = sourceTrackers.get(sourceId);
        System.out.println("[HISTORY DEBUG] markRegistrationComplete called for sourceId=" + sourceId +
                         ", tracker=" + (tracker != null ? "found" : "NULL"));
        if (tracker != null) {
            tracker.markRegistrationComplete();
            System.out.println("[HISTORY DEBUG] Registration marked complete, isAllComplete=" + tracker.isAllComplete() +
                             ", registeredBatches=" + tracker.registeredBatches.size() +
                             ", completedBatches=" + tracker.completedBatches.size());
            if (tracker.isAllComplete()) {
                System.out.println("[HISTORY DEBUG] All batches complete, processing tracker now");
                processCompletedTracker(sourceId, tracker);
            } else {
                System.out.println("[HISTORY DEBUG] Not all batches complete yet, waiting...");
            }
        }
    }

    @Override
    protected void onBlockChange(String batchId, BlockPos3i pos, Block before, Block after) {
        if (!historyEnabled) return;

        for (SourceChangeTracker tracker : sourceTrackers.values()) {
            if (tracker.containsBatch(batchId)) {
                tracker.recordChange(pos, before, after);
                return;
            }
        }
    }

    /** A bulk write's changes go straight into the edit's change set (its tracker found once, not per block). */
    @Override
    protected BulkBlockWriter.ChangeSink changeSink(String batchId) {
        if (!historyEnabled) return null;
        for (SourceChangeTracker tracker : sourceTrackers.values()) {
            if (tracker.containsBatch(batchId)) {
                final ChangeSetImpl changes = tracker.changeSet;
                return changes::recordPacked;
            }
        }
        return null;
    }

    // ==================== 내부 처리 메서드 ====================

    private void revertAndRemoveTracker(String sourceId) {
        SourceChangeTracker tracker = sourceTrackers.remove(sourceId);
        if (tracker == null) return;

        ChangeSet changeSet = tracker.getChangeSet();
        if (changeSet.size() > 0) {
            try {
                changeSet.revert(worldAccess);
            } catch (Exception ignored) {}
        }
    }

    private int saveAndRemoveTracker(String sourceId) {
        SourceChangeTracker tracker = sourceTrackers.remove(sourceId);
        if (tracker == null) return 0;

        ChangeSet changeSet = tracker.getChangeSet();
        int blocksChanged = changeSet.size();
        if (blocksChanged > 0) {
            try {
                historyService.record(sourceId, changeSet);
            } catch (Exception ignored) {}
        }
        return blocksChanged;
    }

    private void processCompletedTracker(String sourceId, SourceChangeTracker tracker) {
        if (!sourceTrackers.remove(sourceId, tracker)) return;

        try {
            ChangeSet changeSet = tracker.getChangeSet();
            System.out.println("[HISTORY DEBUG] Processing completed tracker for sourceId=" + sourceId +
                             ", blocks=" + changeSet.size() +
                             ", cancelled=" + tracker.wasAnyCancelled());

            if (tracker.wasAnyCancelled() && changeSet.size() > 0) {
                System.out.println("[HISTORY DEBUG] Reverting cancelled changes for " + sourceId);
                changeSet.revert(worldAccess);
            } else if (changeSet.size() > 0) {
                System.out.println("[HISTORY DEBUG] Recording " + changeSet.size() + " blocks to history for " + sourceId);
                historyService.record(sourceId, changeSet);
                System.out.println("[HISTORY DEBUG] ✅ History recorded successfully for " + sourceId);
            } else {
                System.out.println("[HISTORY DEBUG] ⚠️ No blocks to record for " + sourceId);
            }
        } catch (Exception e) {
            System.err.println("[HISTORY ERROR] Failed to process tracker for " + sourceId + ": " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ==================== 내부 클래스 ====================

    private static class SourceChangeTracker {
        private final ChangeSetImpl changeSet;
        private final Set<String> registeredBatches = ConcurrentHashMap.newKeySet();
        private final Set<String> completedBatches = ConcurrentHashMap.newKeySet();
        private volatile boolean anyCancelled = false;
        private volatile boolean registrationComplete = false;

        SourceChangeTracker(String sourceId) {
            this.changeSet = new ChangeSetImpl("Command by " + sourceId, sourceId);
        }

        void registerBatch(String batchId) {
            registeredBatches.add(batchId);
        }

        void markRegistrationComplete() {
            registrationComplete = true;
        }

        boolean containsBatch(String batchId) {
            return registeredBatches.contains(batchId);
        }

        void completeBatch(String batchId, boolean cancelled) {
            completedBatches.add(batchId);
            if (cancelled) anyCancelled = true;
        }

        boolean isAllComplete() {
            return registrationComplete &&
                   !registeredBatches.isEmpty() &&
                   completedBatches.size() >= registeredBatches.size();
        }

        boolean wasAnyCancelled() {
            return anyCancelled;
        }

        synchronized void recordChange(BlockPos3i pos, Block before, Block after) {
            changeSet.recordBlockChange(pos, before, after);
        }

        ChangeSet getChangeSet() {
            return changeSet;
        }
    }
}

