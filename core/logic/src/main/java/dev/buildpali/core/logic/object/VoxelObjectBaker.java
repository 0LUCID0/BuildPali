package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Translates a VoxelObject and its Transform3d into absolute world position block entries for baking/committing.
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

        int targetPivotX = pivot.getX() + offset.getX();
        int targetPivotY = pivot.getY() + offset.getY();
        int targetPivotZ = pivot.getZ() + offset.getZ();

        Map<BlockPos3i, ClipboardBlockEntry> result = new HashMap<>();

        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> entry : voxelObject.blocks().entrySet()) {
            BlockPos3i rel = entry.getKey();

            // 1. Scale / Extrude factor
            int sx = rel.getX() * Math.max(1, scale.getX());
            int sy = rel.getY() * Math.max(1, scale.getY());
            int sz = rel.getZ() * Math.max(1, scale.getZ());

            // 2. Rotate around Y axis
            int rx = sx;
            int rz = sz;
            switch (rotY) {
                case 90:
                    rx = -sz;
                    rz = sx;
                    break;
                case 180:
                    rx = -sx;
                    rz = -sz;
                    break;
                case 270:
                    rx = sz;
                    rz = -sx;
                    break;
                default:
                    break; // 0 degrees
            }

            // 3. Absolute target position
            BlockPos3i worldPos = new BlockPos3i(targetPivotX + rx, targetPivotY + sy, targetPivotZ + rz);
            ClipboardBlockEntry bakedEntry = new ClipboardBlockEntry(worldPos, entry.getValue().block(), entry.getValue().entityData());
            result.put(worldPos, bakedEntry);
        }

        return result;
    }
}
