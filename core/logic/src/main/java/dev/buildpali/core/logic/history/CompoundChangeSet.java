package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditIds;
import dev.buildpali.api.io.WorldAccess;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Groups multiple ChangeSets into a single compound unit.
 * When reverted (undo), child ChangeSets are reverted in reverse order.
 * When applied (redo), child ChangeSets are applied in original order.
 */
public class CompoundChangeSet implements ChangeSet {
    private final String id;

    @Override public String getId() { return id; }

    private final String description;
    private final String sourceId;
    private final long timestampMillis;
    private final List<ChangeSet> children;

    public CompoundChangeSet(String description, String sourceId, List<ChangeSet> children) {
        this(EditIds.next(), description, sourceId, System.currentTimeMillis(), children);
    }

    CompoundChangeSet(String id, String description, String sourceId, long timestampMillis, List<ChangeSet> children) {
        this.id = Objects.requireNonNull(id, "id");
        this.description = description != null ? description : "Compound Operation";
        this.sourceId = sourceId != null ? sourceId : "unknown";
        this.timestampMillis = timestampMillis;
        this.children = Collections.unmodifiableList(new ArrayList<>(Objects.requireNonNull(children, "children")));
    }

    long estimatedMemoryBytes() {
        long total = 128L;
        for (ChangeSet cs : children) {
            total += HistoryServiceImpl.estimateChangeSetBytes(cs);
        }
        return total;
    }

    int[] computeBoundsOrNull() {
        int[] out = null;
        for (ChangeSet cs : children) {
            int[] cb = HistoryServiceImpl.boundsOf(cs);
            if (cb == null) continue;
            if (out == null) {
                out = new int[]{ cb[0], cb[1], cb[2], cb[3], cb[4], cb[5] };
            } else {
                if (cb[0] < out[0]) out[0] = cb[0];
                if (cb[1] < out[1]) out[1] = cb[1];
                if (cb[2] < out[2]) out[2] = cb[2];
                if (cb[3] > out[3]) out[3] = cb[3];
                if (cb[4] > out[4]) out[4] = cb[4];
                if (cb[5] > out[5]) out[5] = cb[5];
            }
        }
        return out;
    }

    public List<ChangeSet> getChildren() {
        return children;
    }

    @Override
    public int size() {
        int total = 0;
        for (ChangeSet cs : children) {
            total += cs.size();
        }
        return total;
    }

    @Override
    public void apply(WorldAccess world) {
        for (ChangeSet cs : children) {
            cs.apply(world);
        }
    }

    @Override
    public void revert(WorldAccess world) {
        for (int i = children.size() - 1; i >= 0; i--) {
            children.get(i).revert(world);
        }
    }

    @Override
    public long getTimestampMillis() {
        return timestampMillis;
    }

    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public String getSourceId() {
        return sourceId;
    }
}
