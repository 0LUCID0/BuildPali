package dev.buildpali.core.logic.history;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * Metadata-only handle for an edit ChangeSet spilled to compressed binary disk storage until needed.
 */
public final class DiskBackedChangeSet implements ChangeSet {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-history");

    /** Optional platform codec that streams block-entity data as binary instead of SNBT text. */
    public interface RawBlockDataCodec {
        boolean writeIfSupported(Block block, DataOutputStream out) throws IOException;
        Block read(String id, Map<String, String> props, DataInputStream in) throws IOException;
    }

    /** This edit's file is gone or broken. */
    static final class Unreadable extends InputException {
        private static final long serialVersionUID = 1L;
        final String file;

        Unreadable(Path at) {
            super("msg.history.unreadable", "The saved history of this edit cannot be read: " + at.getFileName(),
                "file", at.getFileName().toString());
            this.file = at.getFileName().toString();
        }
    }

    private static volatile RawBlockDataCodec rawBlockDataCodec;

    /** Registers the platform binary block-entity codec for disk history serialization. */
    public static void setRawBlockDataCodec(RawBlockDataCodec codec) {
        rawBlockDataCodec = codec;
    }

    static RawBlockDataCodec rawBlockDataCodec() {
        return rawBlockDataCodec;
    }

    private final String id;
    private final String description;
    private final String sourceId;
    private final long timestampMillis;
    private final int size;
    private final int[] bounds;
    private final Path diskFile;
    private volatile ChangeSet inflightRef;
    private volatile CompletableFuture<Void> pendingWrite;
    private volatile boolean deleted;
    /** The file's size once it is whole; 0 until then, or when it could not be written. */
    private volatile long bytes;
    /** Read back after a restart: the world may not hold what it left (see CheckedSteps). */
    private final boolean fromBefore;

    DiskBackedChangeSet(String id,
                        String description,
                        String sourceId,
                        long timestampMillis,
                        int size,
                        int[] bounds,
                        Path diskFile,
                        ChangeSet inflightRef,
                        CompletableFuture<Void> pendingWrite) {
        this.id = Objects.requireNonNull(id, "id");
        this.description = description != null ? description : "";
        this.sourceId = sourceId != null ? sourceId : "unknown";
        this.timestampMillis = timestampMillis;
        this.size = size;
        this.bounds = bounds != null ? bounds.clone() : null;
        this.diskFile = Objects.requireNonNull(diskFile, "diskFile");
        this.inflightRef = inflightRef;
        this.pendingWrite = pendingWrite;
        this.fromBefore = false;
    }

    /** A step kept from before a restart. */
    DiskBackedChangeSet(HistoryStore.Step kept, String sourceId, Path diskFile) {
        this.id = kept.id;
        this.description = kept.description;
        this.sourceId = sourceId;
        this.timestampMillis = kept.time;
        this.size = kept.size;
        this.bounds = kept.bounds;
        this.diskFile = diskFile;
        this.bytes = kept.bytes;
        this.fromBefore = true;
    }

    /** Whether this was made before the last restart: whoever takes it back compares the blocks first. */
    public boolean isFromBefore() {
        return fromBefore;
    }

    /** The file's size, 0 while it is not (or could not be) written. */
    long bytes() {
        return bytes;
    }

    void completeWrite(long written) {
        if (written > 0) {
            this.bytes = written;
            this.inflightRef = null;
        }
        this.pendingWrite = null;
    }

    /**
     * Returns whether this edit's affected bounding box intersects the sphere centred at {@code (cx, cy, cz)}.
     */
    public boolean intersectsSphere(int cx, int cy, int cz, int radius) {
        if (radius < 0 || bounds == null) {
            return true;
        }
        long dx = clampDelta(cx, bounds[0], bounds[3]);
        long dy = clampDelta(cy, bounds[1], bounds[4]);
        long dz = clampDelta(cz, bounds[2], bounds[5]);
        long r = radius;
        return dx * dx + dy * dy + dz * dz <= r * r;
    }

    private static long clampDelta(int c, int min, int max) {
        if (c < min) return (long) min - c;
        if (c > max) return (long) c - max;
        return 0L;
    }

    /**
     * Loads the underlying {@link ChangeSet} from disk (or returns the in-flight reference while spilling); an
     * {@link Unreadable} when its file is gone or broken.
     */
    public ChangeSet materialize() {
        ChangeSet cached = inflightRef;
        if (cached != null) {
            return cached;
        }
        CompletableFuture<Void> future = pendingWrite;
        if (future != null) {
            try {
                future.join();
            } catch (RuntimeException ignored) {
            }
            cached = inflightRef;
            if (cached != null) {
                return cached;
            }
        }
        try {
            return BinaryChangeSetCodec.read(diskFile);
        } catch (IOException | RuntimeException e) {
            // an empty edit in its place looked undone: it said so, changed nothing and moved on to the next one
            LOG.error("Could not load binary history {} from {}", id, diskFile, e);
            throw new Unreadable(diskFile);
        }
    }

    void deleteFileQuietly() {
        deleted = true;
        // never waits: the writing thread may be waiting for the lock the caller holds. It deletes the file itself
        // when it finds the step deleted after writing it.
        if (pendingWrite == null) deleteFiles();
    }

    void deleteFiles() {
        HistoryStore.delete(diskFile);
        HistoryStore.delete(HistoryStore.beforeFile(diskFile));
    }

    /** Waits until the background write of this entry has finished (tests and shutdown checks). */
    void awaitWrite() {
        CompletableFuture<Void> future = pendingWrite;
        if (future != null) future.join();
    }

    boolean isDeleted() {
        return deleted;
    }

    boolean hasInflightRef() {
        return inflightRef != null;
    }

    int[] bounds() {
        return bounds;
    }

    Path diskFile() {
        return diskFile;
    }

    @Override public int size() { return size; }
    @Override public void apply(WorldAccess world) { materialize().apply(world); }
    @Override public void revert(WorldAccess world) { materialize().revert(world); }
    @Override public long getTimestampMillis() { return timestampMillis; }
    @Override public String getDescription() { return description; }
    @Override public String getSourceId() { return sourceId; }
    @Override public String getId() { return id; }
}
