package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.PackedBatchOperation;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Translates a VoxelObject and its Transform3d into absolute world position block entries
 * or directly into a {@link PackedBatchOperation} for queue submission.
 */
public final class VoxelObjectBaker {

    private VoxelObjectBaker() {}

    /**
     * Calculates absolute world block entries by applying Transform3d (pivot + offset, rotation, scale) to VoxelObject.
     */
    public static Map<BlockPos3i, ClipboardBlockEntry> bakeToWorld(VoxelObject voxelObject) {
        if (voxelObject == null) {
            return Collections.emptyMap();
        }

        Transform3d transform = voxelObject.transform();
        BlockPos3i pivot = voxelObject.pivot();
        BlockPos3i offset = transform.offset();
        int rotY = transform.rotationY();
        BlockPos3i scale = transform.scale();
        int scaleX = Math.max(1, scale.getX());
        int scaleY = Math.max(1, scale.getY());
        int scaleZ = Math.max(1, scale.getZ());

        int targetPivotX = pivot.getX() + offset.getX();
        int targetPivotY = pivot.getY() + offset.getY();
        int targetPivotZ = pivot.getZ() + offset.getZ();

        Map<BlockPos3i, ClipboardBlockEntry> result = new HashMap<>(voxelObject.blockCount() * 2);

        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> entry : voxelObject.blocks().entrySet()) {
            BlockPos3i rel = entry.getKey();
            int sx = rel.getX() * scaleX;
            int sy = rel.getY() * scaleY;
            int sz = rel.getZ() * scaleZ;

            int worldX = targetPivotX + rotateX(sx, sz, rotY);
            int worldY = targetPivotY + sy;
            int worldZ = targetPivotZ + rotateZ(sx, sz, rotY);

            BlockPos3i worldPos = new BlockPos3i(worldX, worldY, worldZ);
            ClipboardBlockEntry bakedEntry = new ClipboardBlockEntry(worldPos, entry.getValue().block(), entry.getValue().entityData());
            result.put(worldPos, bakedEntry);
        }

        return result;
    }

    /**
     * Bakes a {@link VoxelObject} directly into a {@link PackedBatchOperation} using primitive
     * arrays ({@link PackedPos} and {@link GlobalBlockPalette}), avoiding intermediate HashMap allocation.
     */
    public static PackedBatchOperation bakeToPackedBatch(
        VoxelObject voxelObject,
        String batchId,
        String sourceId,
        int priority
    ) {
        if (voxelObject == null || voxelObject.blocks().isEmpty()) {
            return new PackedBatchOperation(batchId, sourceId, priority, new long[0], new int[0]);
        }

        Transform3d transform = voxelObject.transform();
        BlockPos3i pivot = voxelObject.pivot();
        BlockPos3i offset = transform.offset();
        int rotY = transform.rotationY();
        BlockPos3i scale = transform.scale();
        int scaleX = Math.max(1, scale.getX());
        int scaleY = Math.max(1, scale.getY());
        int scaleZ = Math.max(1, scale.getZ());

        int targetPivotX = pivot.getX() + offset.getX();
        int targetPivotY = pivot.getY() + offset.getY();
        int targetPivotZ = pivot.getZ() + offset.getZ();

        int count = voxelObject.blockCount();
        long[] positions = new long[count];
        int[] ids = new int[count];
        int idx = 0;

        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> entry : voxelObject.blocks().entrySet()) {
            BlockPos3i rel = entry.getKey();
            int sx = rel.getX() * scaleX;
            int sy = rel.getY() * scaleY;
            int sz = rel.getZ() * scaleZ;

            int worldX = targetPivotX + rotateX(sx, sz, rotY);
            int worldY = targetPivotY + sy;
            int worldZ = targetPivotZ + rotateZ(sx, sz, rotY);

            positions[idx] = PackedPos.pack(worldX, worldY, worldZ);
            ids[idx] = GlobalBlockPalette.getOrCreateId(entry.getValue().block());
            idx++;
        }

        return new PackedBatchOperation(batchId, sourceId, priority, positions, ids);
    }

    public static int rotateX(int sx, int sz, int rotationY) {
        switch (rotationY) {
            case 90:
                return -sz;
            case 180:
                return -sx;
            case 270:
                return sz;
            default:
                return sx;
        }
    }

    public static int rotateZ(int sx, int sz, int rotationY) {
        switch (rotationY) {
            case 90:
                return sx;
            case 180:
                return -sz;
            case 270:
                return -sx;
            default:
                return sz;
        }
    }
}
