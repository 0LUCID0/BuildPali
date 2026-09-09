package dev.buildpali.api.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Represents an objectified block assembly with pivot point, relative block matrix,
 * transform metadata, and layer properties.
 */
public final class VoxelObject {
    private final String id;
    private final String name;
    private final BlockPos3i pivot;
    private final Map<BlockPos3i, ClipboardBlockEntry> blocks;
    private final Transform3d transform;
    private final VoxelObjectMetadata metadata;

    public VoxelObject(String id,
                       String name,
                       BlockPos3i pivot,
                       Map<BlockPos3i, ClipboardBlockEntry> blocks,
                       Transform3d transform,
                       VoxelObjectMetadata metadata) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.name = name != null ? name : "VoxelObject-" + id;
        this.pivot = pivot != null ? pivot : new BlockPos3i(0, 0, 0);
        this.blocks = blocks != null ? Collections.unmodifiableMap(new HashMap<>(blocks)) : Collections.emptyMap();
        this.transform = transform != null ? transform : Transform3d.identity();
        this.metadata = metadata != null ? metadata : VoxelObjectMetadata.createDefault("Layer 1");
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public BlockPos3i pivot() {
        return pivot;
    }

    public Map<BlockPos3i, ClipboardBlockEntry> blocks() {
        return blocks;
    }

    public Transform3d transform() {
        return transform;
    }

    public VoxelObjectMetadata metadata() {
        return metadata;
    }

    public VoxelObject withTransform(Transform3d newTransform) {
        return new VoxelObject(this.id, this.name, this.pivot, this.blocks, newTransform, this.metadata);
    }

    public VoxelObject withMetadata(VoxelObjectMetadata newMetadata) {
        return new VoxelObject(this.id, this.name, this.pivot, this.blocks, this.transform, newMetadata);
    }

    public VoxelObject withPivot(BlockPos3i newPivot) {
        return new VoxelObject(this.id, this.name, newPivot, this.blocks, this.transform, this.metadata);
    }

    public int blockCount() {
        return blocks.size();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof VoxelObject)) return false;
        VoxelObject that = (VoxelObject) o;
        return Objects.equals(id, that.id) &&
               Objects.equals(name, that.name) &&
               Objects.equals(pivot, that.pivot) &&
               Objects.equals(blocks, that.blocks) &&
               Objects.equals(transform, that.transform) &&
               Objects.equals(metadata, that.metadata);
    }

    @Override
    public int hashCode() {
        int result = id != null ? id.hashCode() : 0;
        result = 31 * result + (name != null ? name.hashCode() : 0);
        result = 31 * result + (pivot != null ? pivot.hashCode() : 0);
        result = 31 * result + (blocks != null ? blocks.hashCode() : 0);
        result = 31 * result + (transform != null ? transform.hashCode() : 0);
        result = 31 * result + (metadata != null ? metadata.hashCode() : 0);
        return result;
    }
}
