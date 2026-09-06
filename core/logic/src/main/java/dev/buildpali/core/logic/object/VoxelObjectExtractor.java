package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectMetadata;
import dev.buildpali.api.world.BlockPos3i;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Extracts block entries from region bounds and creates a VoxelObject with calculated center pivot.
 */
public final class VoxelObjectExtractor {

    private VoxelObjectExtractor() {}

    /**
     * Extracts a VoxelObject from an absolute block map and bounding coordinates.
     */
    public static VoxelObject extract(String name,
                                     Map<BlockPos3i, ClipboardBlockEntry> absoluteBlocks,
                                     BlockPos3i minPos,
                                     BlockPos3i maxPos) {
        if (minPos == null || maxPos == null) {
            throw new IllegalArgumentException("minPos and maxPos must not be null");
        }

        int minX = Math.min(minPos.getX(), maxPos.getX());
        int minY = Math.min(minPos.getY(), maxPos.getY());
        int minZ = Math.min(minPos.getZ(), maxPos.getZ());

        int maxX = Math.max(minPos.getX(), maxPos.getX());
        int maxY = Math.max(minPos.getY(), maxPos.getY());
        int maxZ = Math.max(minPos.getZ(), maxPos.getZ());

        int pivotX = (minX + maxX) / 2;
        int pivotY = (minY + maxY) / 2;
        int pivotZ = (minZ + maxZ) / 2;
        BlockPos3i pivot = new BlockPos3i(pivotX, pivotY, pivotZ);

        Map<BlockPos3i, ClipboardBlockEntry> relativeMap = new HashMap<>();
        if (absoluteBlocks != null) {
            for (Map.Entry<BlockPos3i, ClipboardBlockEntry> entry : absoluteBlocks.entrySet()) {
                BlockPos3i absPos = entry.getKey();
                BlockPos3i relPos = new BlockPos3i(absPos.getX() - pivotX, absPos.getY() - pivotY, absPos.getZ() - pivotZ);
                ClipboardBlockEntry blockEntry = entry.getValue();
                ClipboardBlockEntry newEntry = new ClipboardBlockEntry(relPos, blockEntry.block(), blockEntry.entityData());
                relativeMap.put(relPos, newEntry);
            }
        }

        String id = UUID.randomUUID().toString();
        VoxelObjectMetadata metadata = VoxelObjectMetadata.createDefault("Selection Layer");
        return new VoxelObject(id, name, pivot, relativeMap, Transform3d.identity(), metadata);
    }
}
