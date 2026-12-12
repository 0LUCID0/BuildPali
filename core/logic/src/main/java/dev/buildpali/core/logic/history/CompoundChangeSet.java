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
    private final String id = EditIds.next();

    @Override public String getId() { return id; }


    private final String description;
    private final String sourceId;
    private final long timestampMillis;
    private final List<ChangeSet> children;

    public CompoundChangeSet(String description, String sourceId, List<ChangeSet> children) {
        this.description = description != null ? description : "Compound Operation";
        this.sourceId = sourceId != null ? sourceId : "unknown";
        this.timestampMillis = System.currentTimeMillis();
        this.children = Collections.unmodifiableList(new ArrayList<>(Objects.requireNonNull(children, "children")));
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
