package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.EditSession;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.EntityData;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Records the block and entity changes of one edit into a change set so it can be committed or rolled back.
 * Manages a single editing session with begin/commit/rollback support.
 */
public class EditSessionImpl implements EditSession {

    private final ChangeSetImpl changeSet;
    private final WorldAccess world;
    private final AtomicReference<String> sourceId = new AtomicReference<>("unknown");
    private volatile boolean active = false;
    private volatile boolean committed = false;

    public EditSessionImpl(String description, WorldAccess world, String sourceId) {
        this.world = Objects.requireNonNull(world, "world cannot be null");
        Objects.requireNonNull(description, "description cannot be null");
        this.changeSet = new ChangeSetImpl(description, sourceId).madeIn(world.getWorldName());
    }

    @Override
    public WorldAccess getWorld() {
        return world;
    }

    @Override
    public void begin() {
        if (active) {
            throw new IllegalStateException("EditSession already active");
        }
        active = true;
    }

    @Override
    public void commit() {
        if (!active) {
            throw new IllegalStateException("EditSession not active");
        }
        if (committed) {
            throw new IllegalStateException("EditSession already committed");
        }
        committed = true;
        active = false;
    }

    @Override
    public void rollback() {
        if (!active) {
            throw new IllegalStateException("EditSession not active");
        }
        changeSet.revert(world);
        active = false;
    }

    @Override
    public void recordChange(BlockPos3i pos, Block before, Block after) {
        Objects.requireNonNull(pos, "pos cannot be null");
        Objects.requireNonNull(before, "before cannot be null");
        Objects.requireNonNull(after, "after cannot be null");

        ensureActive();
        changeSet.recordBlockChange(pos, before, after);
    }

    @Override
    public void recordEntitySpawn(EntityData spawned) {
        Objects.requireNonNull(spawned, "spawned cannot be null");
        ensureActive();
        changeSet.recordEntityChange(new ChangeSetImpl.EntityChange(ChangeSetImpl.EntityChange.Type.SPAWN, null, spawned));
    }

    @Override
    public void recordEntityRemove(EntityData removed) {
        Objects.requireNonNull(removed, "removed cannot be null");
        ensureActive();
        changeSet.recordEntityChange(new ChangeSetImpl.EntityChange(ChangeSetImpl.EntityChange.Type.REMOVE, removed, null));
    }

    @Override
    public void recordEntityModify(EntityData before, EntityData after) {
        Objects.requireNonNull(before, "before cannot be null");
        Objects.requireNonNull(after, "after cannot be null");
        ensureActive();
        changeSet.recordEntityChange(new ChangeSetImpl.EntityChange(ChangeSetImpl.EntityChange.Type.MODIFY, before, after));
    }

    @Override
    public void flush() {
        if (active) {
            throw new IllegalStateException("EditSession still active. Call commit() or rollback() first.");
        }
        world.flush();
    }

    public boolean isActive() {
        return active;
    }

    public boolean isCommitted() {
        return committed;
    }

    public void setSource(String sourceId) {
        if (sourceId != null && !sourceId.isEmpty()) {
            this.sourceId.set(sourceId);
        }
    }

    @Override
    public ChangeSet toChangeSet(String description) {
        if (active) {
            throw new IllegalStateException("Cannot convert active session to ChangeSet. Call commit() first.");
        }
        String desc = description != null ? description : changeSet.getDescription();
        String src = sourceId.get();
        if (changeSet.isEmpty()) {
            return new ChangeSetImpl(desc, src).madeIn(changeSet.getWorldName());
        }
        return ChangeSetImpl.fromSerialized(changeSet.getId(), desc, src, changeSet.getTimestampMillis(),
                changeSet.getBlockChangesInternal(), changeSet.getEntityChangesInternal()).madeIn(changeSet.getWorldName());
    }

    private void ensureActive() {
        if (!active) {
            throw new IllegalStateException("EditSession not active. Call begin() first.");
        }
    }
}
