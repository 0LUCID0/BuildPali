package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import dev.buildpali.api.command.model.CommandRegistry;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.shape.ShapeRegistry;
import dev.buildpali.api.spi.BrushRegistry;
import dev.buildpali.api.spi.ClipboardAccess;
import dev.buildpali.api.spi.ConfigAccess;
import dev.buildpali.api.spi.CoreServices;
import dev.buildpali.api.spi.SelectionAccess;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Selections and history kept in memory, for tests of the MCP service that run without the core mod. */
final class InMemoryCoreServices implements CoreServices {

    private final Map<String, SelectionAccess> selections = new ConcurrentHashMap<>();
    private final HistoryService history = new InMemoryHistoryService();

    @Override public SelectionAccess getSelection(String playerId) {
        return selections.computeIfAbsent(playerId, k -> new InMemorySelectionAccess());
    }
    @Override public ClipboardAccess getClipboard(String playerId) { return null; }
    @Override public HistoryService getHistoryService() { return history; }
    @Override public BatchQueue createBatchQueue(WorldAccess worldAccess) { return null; }
    @Override public CommandRegistry getCommandRegistry() { return null; }
    @Override public BrushRegistry getBrushRegistry() { return null; }
    @Override public Scheduler getScheduler() { return null; }
    @Override public ConfigAccess getConfig() { return null; }
    @Override public ShapeRegistry getShapeRegistry() { return null; }

    private static final class InMemorySelectionAccess implements SelectionAccess {
        private BlockPos3i pos1;
        private BlockPos3i pos2;

        @Override public synchronized BlockPos3i getPos1() { return pos1; }
        @Override public synchronized BlockPos3i getPos2() { return pos2; }
        @Override public synchronized void setPos1(BlockPos3i pos) { this.pos1 = pos; }
        @Override public synchronized void setPos2(BlockPos3i pos) { this.pos2 = pos; }
        @Override public synchronized boolean isComplete() { return pos1 != null && pos2 != null; }

        @Override
        public synchronized BlockPos3i getMin() {
            if (!isComplete()) {
                return null;
            }
            return BlockPos3i.of(
                    Math.min(pos1.getX(), pos2.getX()),
                    Math.min(pos1.getY(), pos2.getY()),
                    Math.min(pos1.getZ(), pos2.getZ()));
        }

        @Override
        public synchronized BlockPos3i getMax() {
            if (!isComplete()) {
                return null;
            }
            return BlockPos3i.of(
                    Math.max(pos1.getX(), pos2.getX()),
                    Math.max(pos1.getY(), pos2.getY()),
                    Math.max(pos1.getZ(), pos2.getZ()));
        }

        @Override
        public synchronized void clear() {
            pos1 = null;
            pos2 = null;
        }
    }

    private static final class InMemoryHistoryService implements HistoryService {
        private final Map<String, Deque<ChangeSet>> undoBySource = new ConcurrentHashMap<>();
        private final Map<String, Deque<ChangeSet>> redoBySource = new ConcurrentHashMap<>();

        @Override
        public synchronized void record(String sourceId, ChangeSet changeSet) {
            Objects.requireNonNull(sourceId, "sourceId");
            Objects.requireNonNull(changeSet, "changeSet");
            undoBySource.computeIfAbsent(sourceId, k -> new ArrayDeque<>()).push(changeSet);
            redoBySource.remove(sourceId);
        }

        @Override
        public synchronized int undo(String sourceId, int times, WorldAccess world) {
            Deque<ChangeSet> undo = undoBySource.get(sourceId);
            if (undo == null || undo.isEmpty()) {
                return 0;
            }
            Deque<ChangeSet> redo = redoBySource.computeIfAbsent(sourceId, k -> new ArrayDeque<>());
            int count = 0;
            while (count < times && !undo.isEmpty()) {
                ChangeSet cs = undo.pop();
                cs.revert(world);
                redo.push(cs);
                count++;
            }
            return count;
        }

        @Override
        public synchronized int redo(String sourceId, int times, WorldAccess world) {
            Deque<ChangeSet> redo = redoBySource.get(sourceId);
            if (redo == null || redo.isEmpty()) {
                return 0;
            }
            Deque<ChangeSet> undo = undoBySource.computeIfAbsent(sourceId, k -> new ArrayDeque<>());
            int count = 0;
            while (count < times && !redo.isEmpty()) {
                ChangeSet cs = redo.pop();
                cs.apply(world);
                undo.push(cs);
                count++;
            }
            return count;
        }

        @Override
        public synchronized void clearHistory(String sourceId) {
            undoBySource.remove(sourceId);
            redoBySource.remove(sourceId);
        }

        @Override
        public synchronized List<ChangeSet> undoList(String sourceId, int max) {
            return slice(undoBySource.get(sourceId), max);
        }

        @Override
        public synchronized List<ChangeSet> redoList(String sourceId, int max) {
            return slice(redoBySource.get(sourceId), max);
        }

        @Override
        public synchronized Set<String> sources() {
            Set<String> all = new LinkedHashSet<>(undoBySource.keySet());
            all.addAll(redoBySource.keySet());
            return Collections.unmodifiableSet(all);
        }

        private static List<ChangeSet> slice(Deque<ChangeSet> deque, int max) {
            if (deque == null || deque.isEmpty() || max <= 0) {
                return Collections.emptyList();
            }
            List<ChangeSet> out = new ArrayList<>();
            for (ChangeSet cs : deque) {
                if (out.size() >= max) {
                    break;
                }
                out.add(cs);
            }
            return out;
        }
    }
}
