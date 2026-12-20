package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.RotationMode;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectMetadata;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.world.BlockPos3i;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import java.util.*;

/**
 * High-performance 3D connected-component voxel instance segmenter.
 * Automatically partitions raw 3D world blocks into distinct, standalone VoxelObjects.
 */
public final class VoxelInstanceSegmenter {

    private static final int DEFAULT_MIN_CLUSTER_SIZE = 5;

    // 6-way orthogonal neighbor offsets
    private static final int[][] NEIGHBORS_6 = {
        {1, 0, 0}, {-1, 0, 0},
        {0, 1, 0}, {0, -1, 0},
        {0, 0, 1}, {0, 0, -1}
    };

    private VoxelInstanceSegmenter() {}

    /**
     * Segments an arbitrary block map into a list of independent VoxelObject instances.
     *
     * @param sourceBlocks the input block map (world coordinates)
     * @param minClusterSize minimum number of blocks required to consider an entity a valid object
     * @return list of segmented VoxelObjects ordered from largest to smallest
     */
    public static List<VoxelObject> segment(Map<BlockPos3i, ClipboardBlockEntry> sourceBlocks, int minClusterSize) {
        if (sourceBlocks == null || sourceBlocks.isEmpty()) {
            return Collections.emptyList();
        }

        // 1. Build fast primitive coordinate lookup set
        Map<Long, ClipboardBlockEntry> packedMap = new HashMap<>(sourceBlocks.size());
        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> entry : sourceBlocks.entrySet()) {
            BlockPos3i pos = entry.getKey();
            if (entry.getValue() != null && !isAir(entry.getValue().block().getId())) {
                packedMap.put(BlockPos3i.pack(pos.getX(), pos.getY(), pos.getZ()), entry.getValue());
            }
        }

        LongOpenHashSet visited = new LongOpenHashSet(packedMap.size());
        List<VoxelObject> objects = new ArrayList<>();
        int objectIndex = 1;

        // 2. 3D Connected-Component Analysis (Breadth-First Search)
        for (Map.Entry<Long, ClipboardBlockEntry> entry : packedMap.entrySet()) {
            long startPos = entry.getKey();
            if (visited.contains(startPos)) {
                continue;
            }

            List<Long> cluster = new ArrayList<>();
            LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
            queue.enqueue(startPos);
            visited.add(startPos);

            int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

            while (!queue.isEmpty()) {
                long current = queue.dequeueLong();
                cluster.add(current);

                int cx = BlockPos3i.unpackX(current);
                int cy = BlockPos3i.unpackY(current);
                int cz = BlockPos3i.unpackZ(current);

                if (cx < minX) minX = cx;
                if (cy < minY) minY = cy;
                if (cz < minZ) minZ = cz;
                if (cx > maxX) maxX = cx;
                if (cy > maxY) maxY = cy;
                if (cz > maxZ) maxZ = cz;

                // Visit 6-way neighbors
                for (int[] offset : NEIGHBORS_6) {
                    long neighbor = BlockPos3i.pack(cx + offset[0], cy + offset[1], cz + offset[2]);
                    if (packedMap.containsKey(neighbor) && !visited.contains(neighbor)) {
                        visited.add(neighbor);
                        queue.enqueue(neighbor);
                    }
                }
            }

            // 3. Filter noise and extract VoxelObject
            if (cluster.size() >= minClusterSize) {
                HalfBlockPos pivot = HalfBlockPos.centreOf(new BlockPos3i(minX, minY, minZ), new BlockPos3i(maxX, maxY, maxZ));
                BlockPos3i anchor = pivot.floorBlock();
                int pivotX = anchor.getX(), pivotY = anchor.getY(), pivotZ = anchor.getZ();

                Map<BlockPos3i, ClipboardBlockEntry> relMap = new HashMap<>(cluster.size());
                for (long packed : cluster) {
                    int x = BlockPos3i.unpackX(packed);
                    int y = BlockPos3i.unpackY(packed);
                    int z = BlockPos3i.unpackZ(packed);

                    BlockPos3i relPos = new BlockPos3i(x - pivotX, y - pivotY, z - pivotZ);
                    ClipboardBlockEntry origEntry = packedMap.get(packed);
                    relMap.put(relPos, new ClipboardBlockEntry(relPos, origEntry.block(), origEntry.entityData()));
                }

                String objId = "obj_" + UUID.randomUUID().toString().substring(0, 8);
                String objName = "SegmentedObject_" + objectIndex++;
                VoxelObjectMetadata metadata = VoxelObjectMetadata.createDefault("Auto Segmented");

                objects.add(new VoxelObject(
                    objId,
                    objName,
                    pivot,
                    relMap,
                    Transform3d.identity(),
                    metadata,
                    VoxelObjectType.UNKNOWN,
                    null,
                    RotationMode.SHEAR,
                    VoxelObject.CURRENT_BAKE_RULE
                ));
            }
        }

        // Sort descending by block volume
        objects.sort((a, b) -> Integer.compare(b.blockCount(), a.blockCount()));
        return objects;
    }

    public static List<VoxelObject> segment(Map<BlockPos3i, ClipboardBlockEntry> sourceBlocks) {
        return segment(sourceBlocks, DEFAULT_MIN_CLUSTER_SIZE);
    }

    private static boolean isAir(String id) {
        if (id == null) return true;
        String lower = id.toLowerCase();
        return lower.endsWith("air") || lower.equals("minecraft:void_air") || lower.equals("minecraft:cave_air");
    }
}
