package dev.buildpali.core.logic.edit.operation;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.io.WorldAccess;
import java.util.concurrent.CompletableFuture;


import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Provides persistence for batch queue state across server restarts.
 * Saves pending batches to disk and restores them on startup.
 */
public class PersistentBatchQueue extends BatchQueueImpl {

    private static final Logger LOGGER = Logger.getLogger(PersistentBatchQueue.class.getName());

    private final Path persistencePath;
    private final boolean persistenceEnabled;
    private final Map<String, PersistedBatch> pendingBatches = new ConcurrentHashMap<>();

    public PersistentBatchQueue(
            Scheduler scheduler,
            WorldAccess worldAccess,
            Path persistencePath,
            boolean persistenceEnabled) {
        super(scheduler, worldAccess);
        this.persistencePath = Objects.requireNonNull(persistencePath, "persistencePath");
        this.persistenceEnabled = persistenceEnabled;

        if (persistenceEnabled) {
            restoreQueue();
        }
    }

    @Override
    public CompletableFuture<BatchResult> submit(BatchOperation batch) {
        if (persistenceEnabled) {
            // Persist batch before submission
            try {
                persistBatch(batch);
            } catch (IOException e) {
                LOGGER.warning("Failed to persist batch " + batch.getBatchId() + ": " + e.getMessage());
            }
        }

        return super.submit(batch).whenComplete((result, error) -> {
            if (persistenceEnabled) {
                // Remove from persistence when complete
                try {
                    removePersisted(batch.getBatchId());
                } catch (IOException e) {
                    LOGGER.warning("Failed to remove persisted batch: " + e.getMessage());
                }
            }
        });
    }

    /**
     * Saves all pending batches to disk.
     */
    public void saveQueue() throws IOException {
        if (!persistenceEnabled) {
            return;
        }

        Files.createDirectories(persistencePath);
        Path indexFile = persistencePath.resolve("queue-index.dat");
        Path tempFile = persistencePath.resolve("queue-index.tmp");

        try (ObjectOutputStream out = new ObjectOutputStream(
                new FileOutputStream(tempFile.toFile()))) {
            out.writeInt(pendingBatches.size());

            for (PersistedBatch batch : pendingBatches.values()) {
                out.writeObject(batch);
            }
        }

        // Atomic rename
        Files.move(tempFile, indexFile, StandardCopyOption.REPLACE_EXISTING);
        LOGGER.info("Saved " + pendingBatches.size() + " pending batches to disk");
    }

    /**
     * Restores pending batches from disk.
     */
    public void restoreQueue() {
        if (!persistenceEnabled) {
            return;
        }

        Path indexFile = persistencePath.resolve("queue-index.dat");
        if (!Files.exists(indexFile)) {
            LOGGER.info("No persisted queue found");
            return;
        }

        try (ObjectInputStream in = new ObjectInputStream(
                new FileInputStream(indexFile.toFile()))) {
            int count = in.readInt();

            for (int i = 0; i < count; i++) {
                PersistedBatch batch = (PersistedBatch) in.readObject();

                // Resubmit batch
                SimpleBatchOperation restored = batch.toBatchOperation();
                submit(restored);

                LOGGER.info("Restored batch: " + batch.batchId);
            }

            LOGGER.info("Restored " + count + " batches from disk");

        } catch (IOException | ClassNotFoundException e) {
            LOGGER.severe("Failed to restore queue: " + e.getMessage());
        }
    }

    /**
     * Clears all persisted data.
     */
    public void clearPersistence() throws IOException {
        if (!persistenceEnabled) {
            return;
        }

        Path indexFile = persistencePath.resolve("queue-index.dat");
        Files.deleteIfExists(indexFile);

        for (String batchId : new ArrayList<>(pendingBatches.keySet())) {
            removePersisted(batchId);
        }

        pendingBatches.clear();
        LOGGER.info("Cleared all persisted batches");
    }

    private void persistBatch(BatchOperation batch) throws IOException {
        PersistedBatch persisted = PersistedBatch.fromBatchOperation(batch);
        pendingBatches.put(batch.getBatchId(), persisted);

        // Save immediately for reliability
        saveQueue();
    }

    private void removePersisted(String batchId) throws IOException {
        pendingBatches.remove(batchId);
        saveQueue();
    }

    /**
     * Serializable representation of a batch operation.
     */
    private static class PersistedBatch implements Serializable {
        private static final long serialVersionUID = 1L;

        final String batchId;
        final String sourceId;
        final int priority;
        final List<PersistedBlockChange> changes;

        PersistedBatch(String batchId, String sourceId, int priority,
                      long timestamp, List<PersistedBlockChange> changes) {
            this.batchId = batchId;
            this.sourceId = sourceId;
            this.priority = priority;
            this.changes = changes;
        }

        static PersistedBatch fromBatchOperation(BatchOperation batch) {
            List<PersistedBlockChange> changes = new ArrayList<>();

            for (BatchOperation.BlockChange change : batch.getBlockChanges()) {
                changes.add(new PersistedBlockChange(
                    change.getPosition().getX(),
                    change.getPosition().getY(),
                    change.getPosition().getZ(),
                    change.getBlock().getId(),
                    new HashMap<>(change.getBlock().getProperties())
                ));
            }

            return new PersistedBatch(
                batch.getBatchId(),
                batch.getSourceId(),
                batch.getPriority(),
                System.currentTimeMillis(),
                changes
            );
        }

        SimpleBatchOperation toBatchOperation() {
            SimpleBatchOperation.Builder builder = new SimpleBatchOperation.Builder(
                batchId,
                sourceId
            ).priority(priority);

            for (PersistedBlockChange change : changes) {
                BlockPos3i pos = BlockPos3i.of(change.x, change.y, change.z);
                Block block = SimpleBlock.of(change.materialId, change.properties);
                builder.addChange(pos, block);
            }

            return builder.build();
        }
    }

    /**
     * Serializable representation of a block change.
     */
    private static class PersistedBlockChange implements Serializable {
        private static final long serialVersionUID = 1L;

        final int x, y, z;
        final String materialId;
        final Map<String, String> properties;

        PersistedBlockChange(int x, int y, int z, String materialId,
                           Map<String, String> properties) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.materialId = materialId;
            this.properties = properties;
        }
    }


    /**
     * Hook for graceful shutdown - saves queue state.
     */
    public void onServerShutdown() {
        if (!persistenceEnabled) {
            return;
        }

        try {
            saveQueue();
            LOGGER.info("Successfully saved queue state on shutdown");
        } catch (IOException e) {
            LOGGER.severe("Failed to save queue on shutdown: " + e.getMessage());
        }
    }

    /**
     * Gets statistics about persisted batches.
     */
    public PersistenceStats getPersistenceStats() {
        return new PersistenceStats(
            pendingBatches.size(),
            calculateTotalBlocks(),
            persistencePath.toString()
        );
    }

    private int calculateTotalBlocks() {
        return pendingBatches.values().stream()
            .mapToInt(batch -> batch.changes.size())
            .sum();
    }

    /**
     * Statistics about persisted data.
     */
    public static class PersistenceStats {
        public final int persistedBatches;
        public final int totalBlocks;
        public final String persistencePath;

        PersistenceStats(int persistedBatches, int totalBlocks, String persistencePath) {
            this.persistedBatches = persistedBatches;
            this.totalBlocks = totalBlocks;
            this.persistencePath = persistencePath;
        }

        @Override
        public String toString() {
            return String.format("Persisted: %d batches (%d blocks) at %s",
                persistedBatches, totalBlocks, persistencePath);
        }
    }
}

