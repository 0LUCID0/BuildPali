package dev.buildpali.api.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * An object made of blocks: its source blocks, a pivot and one total transform, kept apart so turning or moving it is never lossy.
 *
 * <p>The source blocks are keyed by their offset from {@link #anchor()}, the block at (or just below a corner)
 * {@link #pivot()}; they are what was scanned or loaded and are never rewritten by a transform. Where the object stands
 * in the world is always the source baked with {@link #transform()}, by the rule {@link #bakeRule()} names, turning
 * by {@link #rotationMode()}. A procedural {@link #recipe()} may replace the blocks as the source.
 *
 * <p>Parts:
 * <ul>
 *   <li>identity and source: id, name, pivot, blocks, recipe;</li>
 *   <li>placement: transform, rotation mode, bake rule;</li>
 *   <li>copies with one field changed: the {@code with...} methods.</li>
 * </ul>
 */
public final class VoxelObject {

    /** The bake rule this version of BuildPali uses; stored with each object so a later rule change is visible. */
    public static final int CURRENT_BAKE_RULE = 1;

    private final String id;
    private final String name;
    private final HalfBlockPos pivot;
    private final Map<BlockPos3i, ClipboardBlockEntry> blocks;
    private final Transform3d transform;
    private final VoxelObjectMetadata metadata;
    private final VoxelObjectType objectType;
    private final ProceduralRecipe recipe;
    private final RotationMode rotationMode;
    private final int bakeRule;

    public VoxelObject(String id,
                       String name,
                       HalfBlockPos pivot,
                       Map<BlockPos3i, ClipboardBlockEntry> blocks,
                       Transform3d transform,
                       VoxelObjectMetadata metadata) {
        this(id, name, pivot, blocks, transform, metadata, VoxelObjectType.UNKNOWN, null, RotationMode.SHEAR, CURRENT_BAKE_RULE);
    }

    public VoxelObject(String id,
                       String name,
                       HalfBlockPos pivot,
                       Map<BlockPos3i, ClipboardBlockEntry> blocks,
                       Transform3d transform,
                       VoxelObjectMetadata metadata,
                       VoxelObjectType objectType,
                       ProceduralRecipe recipe,
                       RotationMode rotationMode,
                       int bakeRule) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.name = name != null ? name : "VoxelObject-" + id;
        this.pivot = pivot != null ? pivot : HalfBlockPos.ZERO;
        this.blocks = blocks != null ? Collections.unmodifiableMap(new HashMap<>(blocks)) : Collections.emptyMap();
        this.transform = transform != null ? transform : Transform3d.identity();
        this.metadata = metadata != null ? metadata : VoxelObjectMetadata.createDefault("Layer 1");
        this.objectType = objectType != null ? objectType : VoxelObjectType.UNKNOWN;
        this.recipe = recipe;
        this.rotationMode = rotationMode != null ? rotationMode : RotationMode.SHEAR;
        this.bakeRule = bakeRule > 0 ? bakeRule : CURRENT_BAKE_RULE;
    }

    public String id() { return id; }
    public String name() { return name; }

    /** The point the object turns about, in world block-centre coordinates (may sit on a block corner). */
    public HalfBlockPos pivot() { return pivot; }

    /** The world block the source keys count from: the pivot's block, or the one toward -X/-Y/-Z when on a corner. */
    public BlockPos3i anchor() { return pivot.floorBlock(); }

    /** The source blocks, keyed by offset from {@link #anchor()}; never rewritten by a transform. */
    public Map<BlockPos3i, ClipboardBlockEntry> blocks() { return blocks; }

    public Transform3d transform() { return transform; }
    public VoxelObjectMetadata metadata() { return metadata; }
    public VoxelObjectType objectType() { return objectType; }
    public ProceduralRecipe recipe() { return recipe; }
    public RotationMode rotationMode() { return rotationMode; }
    public int bakeRule() { return bakeRule; }

    public VoxelObject withTransform(Transform3d t) {
        return new VoxelObject(id, name, pivot, blocks, t, metadata, objectType, recipe, rotationMode, bakeRule);
    }

    public VoxelObject withName(String n) {
        return new VoxelObject(id, n, pivot, blocks, transform, metadata, objectType, recipe, rotationMode, bakeRule);
    }

    public VoxelObject withMetadata(VoxelObjectMetadata m) {
        return new VoxelObject(id, name, pivot, blocks, transform, m, objectType, recipe, rotationMode, bakeRule);
    }

    /** The same source at another pivot: the source keys are re-counted so the blocks stay where they were. */
    public VoxelObject withPivot(HalfBlockPos p) {
        BlockPos3i from = anchor();
        BlockPos3i to = p.floorBlock();
        int dx = from.getX() - to.getX(), dy = from.getY() - to.getY(), dz = from.getZ() - to.getZ();
        Map<BlockPos3i, ClipboardBlockEntry> moved = new HashMap<>(blocks.size() * 2);
        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> e : blocks.entrySet()) {
            BlockPos3i k = e.getKey();
            BlockPos3i nk = new BlockPos3i(k.getX() + dx, k.getY() + dy, k.getZ() + dz);
            moved.put(nk, new ClipboardBlockEntry(nk, e.getValue().block(), e.getValue().entityData()));
        }
        return new VoxelObject(id, name, p, moved, transform, metadata, objectType, recipe, rotationMode, bakeRule);
    }

    /** A new source (an explicit bake or an absorbed world edit), keyed from the same anchor. */
    public VoxelObject withBlocks(Map<BlockPos3i, ClipboardBlockEntry> newBlocks) {
        return new VoxelObject(id, name, pivot, newBlocks, transform, metadata, objectType, recipe, rotationMode, bakeRule);
    }

    public VoxelObject withObjectType(VoxelObjectType t) {
        return new VoxelObject(id, name, pivot, blocks, transform, metadata, t, recipe, rotationMode, bakeRule);
    }

    public VoxelObject withRecipe(ProceduralRecipe r) {
        return new VoxelObject(id, name, pivot, blocks, transform, metadata, objectType, r, rotationMode, bakeRule);
    }

    public VoxelObject withRotationMode(RotationMode m) {
        return new VoxelObject(id, name, pivot, blocks, transform, metadata, objectType, recipe, m, bakeRule);
    }

    public int blockCount() {
        return blocks.size();
    }

    /** Lowest corner of the source as scanned (before the transform), in world blocks. */
    public BlockPos3i minBound() {
        BlockPos3i a = anchor();
        if (blocks.isEmpty()) return a;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        for (BlockPos3i rel : blocks.keySet()) {
            minX = Math.min(minX, rel.getX());
            minY = Math.min(minY, rel.getY());
            minZ = Math.min(minZ, rel.getZ());
        }
        return new BlockPos3i(a.getX() + minX, a.getY() + minY, a.getZ() + minZ);
    }

    /** Highest corner of the source as scanned (before the transform), in world blocks. */
    public BlockPos3i maxBound() {
        BlockPos3i a = anchor();
        if (blocks.isEmpty()) return a;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos3i rel : blocks.keySet()) {
            maxX = Math.max(maxX, rel.getX());
            maxY = Math.max(maxY, rel.getY());
            maxZ = Math.max(maxZ, rel.getZ());
        }
        return new BlockPos3i(a.getX() + maxX, a.getY() + maxY, a.getZ() + maxZ);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof VoxelObject)) return false;
        VoxelObject that = (VoxelObject) o;
        return id.equals(that.id) && name.equals(that.name) && pivot.equals(that.pivot)
            && blocks.equals(that.blocks) && transform.equals(that.transform) && metadata.equals(that.metadata)
            && objectType == that.objectType && Objects.equals(recipe, that.recipe)
            && rotationMode == that.rotationMode && bakeRule == that.bakeRule;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, pivot, blocks, transform, metadata, objectType, recipe, rotationMode, bakeRule);
    }
}
