package dev.buildpali.api.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Represents an objectified block assembly with pivot point, relative block matrix,
 * transform metadata, semantic classification, and procedural generation recipe.
 */
public final class VoxelObject {
    private final String id;
    private final String name;
    private final BlockPos3i pivot;
    private final Map<BlockPos3i, ClipboardBlockEntry> blocks;
    private final Transform3d transform;
    private final VoxelObjectMetadata metadata;
    private final VoxelObjectType objectType;
    private final ProceduralRecipe recipe;

    public VoxelObject(String id,
                       String name,
                       BlockPos3i pivot,
                       Map<BlockPos3i, ClipboardBlockEntry> blocks,
                       Transform3d transform,
                       VoxelObjectMetadata metadata) {
        this(id, name, pivot, blocks, transform, metadata, VoxelObjectType.UNKNOWN, null);
    }

    public VoxelObject(String id,
                       String name,
                       BlockPos3i pivot,
                       Map<BlockPos3i, ClipboardBlockEntry> blocks,
                       Transform3d transform,
                       VoxelObjectMetadata metadata,
                       VoxelObjectType objectType,
                       ProceduralRecipe recipe) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.name = name != null ? name : "VoxelObject-" + id;
        this.pivot = pivot != null ? pivot : new BlockPos3i(0, 0, 0);
        this.blocks = blocks != null ? Collections.unmodifiableMap(new HashMap<>(blocks)) : Collections.emptyMap();
        this.transform = transform != null ? transform : Transform3d.identity();
        this.metadata = metadata != null ? metadata : VoxelObjectMetadata.createDefault("Layer 1");
        this.objectType = objectType != null ? objectType : VoxelObjectType.UNKNOWN;
        this.recipe = recipe;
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

    public VoxelObjectType objectType() {
        return objectType;
    }

    public ProceduralRecipe recipe() {
        return recipe;
    }

    public VoxelObject withTransform(Transform3d newTransform) {
        return new VoxelObject(this.id, this.name, this.pivot, this.blocks, newTransform, this.metadata, this.objectType, this.recipe);
    }

    public VoxelObject withMetadata(VoxelObjectMetadata newMetadata) {
        return new VoxelObject(this.id, this.name, this.pivot, this.blocks, this.transform, newMetadata, this.objectType, this.recipe);
    }

    public VoxelObject withPivot(BlockPos3i newPivot) {
        return new VoxelObject(this.id, this.name, newPivot, this.blocks, this.transform, this.metadata, this.objectType, this.recipe);
    }

    public VoxelObject withObjectType(VoxelObjectType newType) {
        return new VoxelObject(this.id, this.name, this.pivot, this.blocks, this.transform, this.metadata, newType, this.recipe);
    }

    public VoxelObject withRecipe(ProceduralRecipe newRecipe) {
        return new VoxelObject(this.id, this.name, this.pivot, this.blocks, this.transform, this.metadata, this.objectType, newRecipe);
    }

    public int blockCount() {
        return blocks.size();
    }

    public BlockPos3i minBound() {
        if (blocks.isEmpty()) return pivot;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        for (BlockPos3i rel : blocks.keySet()) {
            if (rel.getX() < minX) minX = rel.getX();
            if (rel.getY() < minY) minY = rel.getY();
            if (rel.getZ() < minZ) minZ = rel.getZ();
        }
        return new BlockPos3i(pivot.getX() + minX, pivot.getY() + minY, pivot.getZ() + minZ);
    }

    public BlockPos3i maxBound() {
        if (blocks.isEmpty()) return pivot;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos3i rel : blocks.keySet()) {
            if (rel.getX() > maxX) maxX = rel.getX();
            if (rel.getY() > maxY) maxY = rel.getY();
            if (rel.getZ() > maxZ) maxZ = rel.getZ();
        }
        return new BlockPos3i(pivot.getX() + maxX, pivot.getY() + maxY, pivot.getZ() + maxZ);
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
               Objects.equals(metadata, that.metadata) &&
               objectType == that.objectType &&
               Objects.equals(recipe, that.recipe);
    }

    @Override
    public int hashCode() {
        int result = id != null ? id.hashCode() : 0;
        result = 31 * result + (name != null ? name.hashCode() : 0);
        result = 31 * result + (pivot != null ? pivot.hashCode() : 0);
        result = 31 * result + (blocks != null ? blocks.hashCode() : 0);
        result = 31 * result + (transform != null ? transform.hashCode() : 0);
        result = 31 * result + (metadata != null ? metadata.hashCode() : 0);
        result = 31 * result + (objectType != null ? objectType.hashCode() : 0);
        result = 31 * result + (recipe != null ? recipe.hashCode() : 0);
        return result;
    }
}
