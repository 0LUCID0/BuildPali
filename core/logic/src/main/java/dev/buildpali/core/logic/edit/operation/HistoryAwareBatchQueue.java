package dev.buildpali.core.logic.edit.operation;
import dev.buildpali.api.concurrency.Scheduler;


import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditEvents;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.history.ChangeSetImpl;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import dev.buildpali.core.logic.history.OthersReach;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 히스토리 추적 기능을 제공하는 BatchQueue 확장 클래스.
 * 블록 변경 사항을 자동으로 기록하여 undo/redo 기능을 지원한다.
 *
 * 변경 사항은 배치 단위가 아닌 소스(명령어) 단위로 추적된다.
 * 이를 통해 취소 시 해당 명령어의 모든 변경 사항을 되돌릴 수 있다.
 */
public class HistoryAwareBatchQueue extends BatchQueueImpl {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-history");

    private final HistoryService historyService;
    private final WorldAccess worldAccess;
    private final Map<String, SourceChangeTracker> sourceTrackers = new ConcurrentHashMap<>();
    private final Map<String, Integer> lastStoppedBlockCounts = new ConcurrentHashMap<>();
    private final boolean historyEnabled;
    /** Where others could undo or redo; null: not known, so anywhere. */
    private final OthersReach reach;

    public HistoryAwareBatchQueue(
            Scheduler scheduler,
            WorldAccess worldAccess,
            HistoryService historyService,
            boolean historyEnabled) {
        super(scheduler, worldAccess);
        this.worldAccess = worldAccess;
        this.historyService = Objects.requireNonNull(historyService, "historyService");
        this.historyEnabled = historyEnabled;
        this.reach = historyService instanceof HistoryServiceImpl ? ((HistoryServiceImpl) historyService).reach() : null;
    }

    @Override
    public CompletableFuture<BatchResult> submit(BatchOperation batch) {
        if (!historyEnabled) {
            return super.submit(batch);
        }

        String sourceId = batch.getSourceId();
        LOG.trace("Batch submitted: {} for {}", batch.getBatchId(), sourceId);

        SourceChangeTracker tracker = sourceTrackers.computeIfAbsent(sourceId, k -> {
            SourceChangeTracker started = new SourceChangeTracker(sourceId, worldAccess == null ? null : worldAccess.getWorldName(), reach);
            if (reach != null) reach.opened(sourceId);
            EditEvents.started(sourceId, started.changeSet.getId());
            return started;
        });
        tracker.registerBatch(batch.getBatchId());
        LOG.trace("Batch registered, {} for {}", tracker.registeredBatches.size(), sourceId);

        return super.submit(batch).thenApply(result -> {
            LOG.trace("Batch completed: {}, cancelled {}", batch.getBatchId(), result.wasCancelled());
            tracker.completeBatch(batch.getBatchId(), result.wasCancelled());
            if (tracker.isAllComplete()) {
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
     * 모든 배치가 등록되었음을 표시한다.
     * 완료 추적 전에 모든 배치 제출 후 호출해야 한다.
     */
    public void markRegistrationComplete(String sourceId) {
        SourceChangeTracker tracker = sourceTrackers.get(sourceId);
        LOG.trace("Registration complete for {} (tracker {})", sourceId, tracker != null ? "found" : "missing");
        if (tracker != null) {
            tracker.markRegistrationComplete();
            LOG.trace("{} of {} batches done for {}", tracker.completedBatches.size(), tracker.registeredBatches.size(), sourceId);
            if (tracker.isAllComplete()) {
                processCompletedTracker(sourceId, tracker);
            }
        }
    }

    @Override
    protected boolean recordsBlockChanges() {
        return historyEnabled || super.recordsBlockChanges();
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
                return new BulkBlockWriter.ChangeSink() {
                    @Override
                    public void changed(long packedPos, Block before, Block after) {
                        changes.recordPacked(packedPos, before, after);
                    }

                    @Override
                    public boolean wantsKept(int x0, int y0, int z0, int x1, int y1, int z1) {
                        return tracker.othersMayReach(x0, y0, z0, x1, y1, z1);
                    }

                    @Override
                    public void kept(long packedPos, Block block) {
                        changes.recordKept(packedPos, block);
                    }

                    @Override
                    public void keptBox(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
                        changes.recordKeptBox(x0, y0, z0, x1, y1, z1, block);
                    }

                    @Override
                    public void sectionChanged(int sectionX, int sectionY, int sectionZ,
                                               Block[] beforePalette, short[] beforeIndicesOrNull,
                                               Block afterUniform, int changedCount) {
                        changes.recordSectionUniform(sectionX, sectionY, sectionZ,
                            beforePalette, beforeIndicesOrNull, afterUniform);
                    }

                    @Override
                    public void sectionChangedMixed(int sectionX, int sectionY, int sectionZ,
                                                    Block[] beforePalette, short[] beforeIndicesOrNull,
                                                    Block[] afterPalette, short[] afterIndicesOrNull,
                                                    int changedCount) {
                        changes.recordSection(sectionX, sectionY, sectionZ,
                            beforePalette, beforeIndicesOrNull, afterPalette, afterIndicesOrNull);
                    }
                };
            }
        }
        return null;
    }

    // ==================== 내부 처리 메서드 ====================

    private void revertAndRemoveTracker(String sourceId) {
        SourceChangeTracker tracker = sourceTrackers.remove(sourceId);
        if (tracker == null) return;

        ChangeSet changeSet = tracker.getChangeSet();
        EditEvents.finished(sourceId, changeSet.getId(), EditEvents.Status.REVERTED, 0);
        if (changeSet.size() > 0) {
            try {
                changeSet.revert(worldAccess);
            } catch (Exception e) {
                LOG.error("Could not revert the cancelled edit {}", sourceId, e);
            }
        }
        ended(sourceId);
    }

    private int saveAndRemoveTracker(String sourceId) {
        SourceChangeTracker tracker = sourceTrackers.remove(sourceId);
        if (tracker == null) return 0;

        ChangeSet changeSet = tracker.getChangeSet();
        int blocksChanged = changeSet.size();
        boolean empty = tracker.changeSet.isEmpty();
        if (empty) {
            EditEvents.finished(sourceId, changeSet.getId(), EditEvents.Status.EMPTY, 0);
        }
        if (!empty) {
            try {
                historyService.record(sourceId, changeSet);
            } catch (Exception e) {
                LOG.error("Could not record the stopped edit {} ({} blocks) for undo", sourceId, blocksChanged, e);
            }
        }
        ended(sourceId);
        return blocksChanged;
    }

    private void processCompletedTracker(String sourceId, SourceChangeTracker tracker) {
        if (!sourceTrackers.remove(sourceId, tracker)) return;

        try {
            ChangeSet changeSet = tracker.getChangeSet();
            LOG.trace("Edit {} done: {} blocks, cancelled {}", sourceId, changeSet.size(), tracker.wasAnyCancelled());

            if (tracker.wasAnyCancelled() && changeSet.size() > 0) {
                LOG.debug("Reverting the cancelled edit {}", sourceId);
                EditEvents.finished(sourceId, changeSet.getId(), EditEvents.Status.REVERTED, 0);
                changeSet.revert(worldAccess);
            } else if (!tracker.wasAnyCancelled() && !tracker.changeSet.isEmpty()) {   // one that only kept blocks is a step too: its cells are its own
                LOG.trace("Recording {} blocks to history for {}", changeSet.size(), sourceId);
                historyService.record(sourceId, changeSet);
            } else {
                LOG.trace("No blocks to record for {}", sourceId);
                EditEvents.finished(sourceId, changeSet.getId(), EditEvents.Status.EMPTY, 0);
            }
        } catch (Exception e) {
            LOG.error("Could not record or revert the edit {}", sourceId, e);
        } finally {
            ended(sourceId);
        }
    }

    private void ended(String sourceId) {
        if (reach != null) reach.closed(sourceId);
    }

    // ==================== 내부 클래스 ====================

    private static class SourceChangeTracker {
        private final ChangeSetImpl changeSet;
        private final Set<String> registeredBatches = ConcurrentHashMap.newKeySet();
        private final Set<String> completedBatches = ConcurrentHashMap.newKeySet();
        private volatile boolean anyCancelled = false;
        private volatile boolean registrationComplete = false;

        private final OthersReach.View others;

        SourceChangeTracker(String sourceId, String worldName, OthersReach reach) {
            this.others = reach == null ? null : reach.view(sourceId, worldName);
            this.changeSet = new ChangeSetImpl("Command by " + sourceId, sourceId).madeIn(worldName);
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

        boolean othersMayReach(int x0, int y0, int z0, int x1, int y1, int z1) {
            return others == null || others.mayReach(x0, y0, z0, x1, y1, z1);
        }

        void recordChange(BlockPos3i pos, Block before, Block after) {
            record(PackedPos.pack(pos.getX(), pos.getY(), pos.getZ()), before, after);
        }

        /** One cell written alone: a change, or a cell kept when that can matter. */
        synchronized void record(long packed, Block before, Block after) {
            if (!BulkBlockWriter.sameBlock(before, after)) {
                changeSet.recordPacked(packed, before, after);
                return;
            }
            int x = PackedPos.unpackX(packed), y = PackedPos.unpackY(packed), z = PackedPos.unpackZ(packed);
            if (othersMayReach(x, y, z, x, y, z)) changeSet.recordKept(packed, before);
        }

        ChangeSet getChangeSet() {
            return changeSet;
        }
    }
}

