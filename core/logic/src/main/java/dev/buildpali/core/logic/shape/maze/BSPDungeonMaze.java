package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;

import java.util.*;

/**
 * Optimized BSP (Binary Space Partitioning) Dungeon Generator.
 *
 * Key Optimizations:
 * 1. ITERATIVE Split - No recursion, uses ArrayDeque for stack safety
 * 2. SIBLING Connection - Corridors connect sibling containers only (no spaghetti)
 * 3. BitSet for floor/wall tracking - Memory efficient
 * 4. Pre-allocated collections - Reduced GC pressure
 * 5. Room wall preservation - Corridors don't destroy room walls
 *
 * Algorithm Flow:
 * 1. Create root container covering entire region
 * 2. Iteratively split containers (40-60% split ratio to avoid thin strips)
 * 3. Place rooms inside leaf containers with padding
 * 4. Connect siblings during split phase (store connections)
 * 5. Generate walls around floors, create doorways where corridors meet rooms
 */
public class BSPDungeonMaze implements MazeAlgorithm {

    // Minimum container size before stopping splits
    private static final int MIN_CONTAINER_SIZE = 6;

    // Split ratio constraints (40%-60%) to avoid thin strips
    private static final double MIN_SPLIT_RATIO = 0.40;
    private static final double MAX_SPLIT_RATIO = 0.60;

    @Override
    public String getAlgorithmId() {
        return "bsp";
    }

    @Override
    public MazeResult generate(int minX, int minY, int minZ,
                               int maxX, int maxY, int maxZ,
                               RoomSizeSpec spec, int wallThickness, Random random) {
        // Get corridor width from spec (0 = auto, 1+ = manual)
        int corridorWidthHint = spec.getCorridorWidth();

        return generateInternal(minX, minY, minZ, maxX, maxY, maxZ,
                                spec, wallThickness, corridorWidthHint, random);
    }

    private MazeResult generateInternal(int minX, int minY, int minZ,
                               int maxX, int maxY, int maxZ,
                               RoomSizeSpec spec, int wallThickness, int corridorWidthHint, Random random) {

        final int regionWidth = maxX - minX + 1;
        final int regionDepth = maxZ - minZ + 1;
        final int height = maxY - minY + 1;

        // ========== 1. CREATE ROOT CONTAINER ==========
        Container root = new Container(0, 0, regionWidth, regionDepth, null);

        // Calculate minimum container size based on room spec
        int minRoomSize = Math.max(spec.getMinWidth(), spec.getMinDepth()) + wallThickness * 2 + 2;
        int minContainerSize = Math.max(MIN_CONTAINER_SIZE, minRoomSize);

        // ========== 2. ITERATIVE BSP SPLIT ==========
        // Store sibling connections during split for corridor generation
        List<SiblingConnection> siblingConnections = new ArrayList<>();
        splitContainersIterative(root, minContainerSize, random, siblingConnections);

        // ========== 3. COLLECT LEAF CONTAINERS ==========
        List<Container> leaves = collectLeavesIterative(root);

        // ========== 4. PLACE ROOMS IN LEAVES ==========
        List<Room> rooms = new ArrayList<>(leaves.size());
        for (Container leaf : leaves) {
            Room room = placeRoomInContainer(leaf, spec, wallThickness, random);
            if (room != null) {
                leaf.room = room;
                rooms.add(room);
            }
        }

        // ========== 5. BUILD FLOOR/WALL MAPS ==========
        BitSet isFloor = new BitSet(regionWidth * regionDepth);
        BitSet isRoomInterior = new BitSet(regionWidth * regionDepth);

        // Mark room interiors (excluding walls)
        for (Room room : rooms) {
            BSPDungeonCarver.carveRoomInterior(room, regionWidth, regionDepth, isFloor, isRoomInterior);
        }

        // ========== 6. CARVE CORRIDORS (SIBLING CONNECTIONS) ==========
        Set<Long> carvedCorridors = new HashSet<>(); // Prevent duplicates

        // corridorWidthHint: 0 = 자동 계산, 1+ = 수동 폭
        final boolean useAutoCorridorWidth = (corridorWidthHint <= 0);
        final int selectionAvgSize = (regionWidth + regionDepth) / 2;
        final boolean forceParityMismatch = spec.isForceParityMismatch();

        // 실제 사용된 복도 폭 추적
        int maxHorizontalWidth = 0;
        int maxVerticalWidth = 0;

        for (SiblingConnection conn : siblingConnections) {
            Room leftRoom = findRoomInContainer(conn.left);
            Room rightRoom = findRoomInContainer(conn.right);

            if (leftRoom != null && rightRoom != null && leftRoom != rightRoom) {
                // Create unique corridor key
                long key = BSPDungeonCarver.createCorridorKey(leftRoom, rightRoom);
                if (!carvedCorridors.contains(key)) {
                    carvedCorridors.add(key);

                    int horizontalWidth, verticalWidth;

                    if (useAutoCorridorWidth) {
                        // 자동 계산: 수평/수직 복도 폭을 방 크기에 따라 별도 계산
                        int[] widths = BSPDungeonCarver.calculateCorridorWidths(leftRoom, rightRoom);
                        horizontalWidth = widths[0];
                        verticalWidth = widths[1];
                    } else {
                        // 수동 설정: 동일한 폭 사용
                        horizontalWidth = corridorWidthHint;
                        verticalWidth = corridorWidthHint;
                    }

                    // 홀짝 조정 (강제 플래그가 없을 때만)
                    if (!forceParityMismatch) {
                        // 수평 복도는 방의 depth 기준
                        int avgDepth = (leftRoom.depth + rightRoom.depth) / 2;
                        horizontalWidth = RoomSizeSpec.adjustCorridorParity(avgDepth, horizontalWidth, selectionAvgSize);

                        // 수직 복도는 방의 width 기준
                        int avgWidth = (leftRoom.width + rightRoom.width) / 2;
                        verticalWidth = RoomSizeSpec.adjustCorridorParity(avgWidth, verticalWidth, selectionAvgSize);
                    }

                    // 최대 복도 폭 추적
                    maxHorizontalWidth = Math.max(maxHorizontalWidth, horizontalWidth);
                    maxVerticalWidth = Math.max(maxVerticalWidth, verticalWidth);

                    BSPDungeonCarver.carveCorridor(leftRoom, rightRoom, horizontalWidth, verticalWidth,
                                  regionWidth, regionDepth, isFloor, isRoomInterior);
                }
            }
        }

        // 최종 복도 폭 저장 (나중에 MazeResult에 설정)
        final int finalMaxHWidth = maxHorizontalWidth;
        final int finalMaxVWidth = maxVerticalWidth;

        // ========== 7. CREATE DOORWAYS ==========
        // Where corridors meet room walls, open doorways
        for (Room room : rooms) {
            BSPDungeonCarver.createDoorways(room, regionWidth, regionDepth, isFloor);
        }

        // ========== 8. GENERATE WALL POSITIONS ==========
        List<BlockPos3i> wallPositions = new ArrayList<>();
        List<BlockPos3i> floorPositions = new ArrayList<>();

        for (int x = 0; x < regionWidth; x++) {
            for (int z = 0; z < regionDepth; z++) {
                int idx = x * regionDepth + z;

                if (isFloor.get(idx)) {
                    floorPositions.add(BlockPos3i.of(minX + x, minY, minZ + z));
                } else if (BSPDungeonCarver.isAdjacentToFloor(x, z, regionWidth, regionDepth, isFloor)) {
                    // Generate walls for full height
                    for (int y = 0; y < height; y++) {
                        wallPositions.add(BlockPos3i.of(minX + x, minY + y, minZ + z));
                    }
                }
            }
        }

        // Convert rooms to world coordinates
        List<Room> worldRooms = new ArrayList<>(rooms.size());
        for (Room room : rooms) {
            worldRooms.add(new Room(minX + room.x, minZ + room.z, room.width, room.depth));
        }

        MazeResult result = new MazeResult(wallPositions, floorPositions, Collections.emptyList(), worldRooms);

        // BSP는 랜덤 크기를 지원하므로 "다양함"으로 표시
        // 평균 방 크기 계산
        if (!rooms.isEmpty()) {
            int avgWidth = 0, avgDepth = 0;
            for (Room room : rooms) {
                avgWidth += room.width;
                avgDepth += room.depth;
            }
            avgWidth /= rooms.size();
            avgDepth /= rooms.size();
            // BSP는 랜덤 크기를 지원하므로 wasAdjusted = false
            result.withActualSize(avgWidth, avgDepth, spec.toString(), false);
        }

        // 실제 사용된 복도 폭 설정
        result.withActualCorridorWidth(finalMaxHWidth, finalMaxVWidth);

        return result;
    }

    // ==================== ITERATIVE BSP SPLIT ====================

    /**
     * Splits containers iteratively using ArrayDeque (no recursion).
     * Records sibling connections for corridor generation.
     *
     * Split constraints:
     * - Only split if container is large enough (>= minSize * 2)
     * - Split ratio constrained to 40%-60% to avoid thin strips
     * - Split direction based on aspect ratio
     */
    private void splitContainersIterative(Container root, int minSize, Random random,
                                          List<SiblingConnection> connections) {
        Deque<Container> toProcess = new ArrayDeque<>();
        toProcess.add(root);

        while (!toProcess.isEmpty()) {
            Container container = toProcess.poll();

            // Check if container is large enough to split
            boolean canSplitWidth = container.width >= minSize * 2;
            boolean canSplitDepth = container.depth >= minSize * 2;

            if (!canSplitWidth && !canSplitDepth) {
                continue; // Leaf node - too small to split
            }

            // Determine split direction based on aspect ratio
            boolean splitHorizontal = determineSplitDirection(container, canSplitWidth, canSplitDepth, random);

            // Calculate split position (constrained to 40%-60%)
            Container left, right;

            if (splitHorizontal) {
                // Split along Z axis
                int minSplit = Math.max(minSize, (int)(container.depth * MIN_SPLIT_RATIO));
                int maxSplit = Math.min(container.depth - minSize, (int)(container.depth * MAX_SPLIT_RATIO));

                if (minSplit >= maxSplit) continue;

                int split = minSplit + random.nextInt(maxSplit - minSplit + 1);
                left = new Container(container.x, container.z, container.width, split, container);
                right = new Container(container.x, container.z + split,
                                      container.width, container.depth - split, container);
            } else {
                // Split along X axis
                int minSplit = Math.max(minSize, (int)(container.width * MIN_SPLIT_RATIO));
                int maxSplit = Math.min(container.width - minSize, (int)(container.width * MAX_SPLIT_RATIO));

                if (minSplit >= maxSplit) continue;

                int split = minSplit + random.nextInt(maxSplit - minSplit + 1);
                left = new Container(container.x, container.z, split, container.depth, container);
                right = new Container(container.x + split, container.z,
                                      container.width - split, container.depth, container);
            }

            container.left = left;
            container.right = right;

            // Record sibling connection for corridor generation
            connections.add(new SiblingConnection(left, right));

            // Add children to processing queue
            toProcess.add(left);
            toProcess.add(right);
        }
    }

    /**
     * Determines split direction based on aspect ratio.
     * Prefers splitting the longer dimension.
     */
    private boolean determineSplitDirection(Container c, boolean canWidth, boolean canDepth, Random random) {
        if (!canWidth) return true;  // Must split horizontally
        if (!canDepth) return false; // Must split vertically

        double ratio = (double) c.width / c.depth;

        if (ratio > 1.5) {
            // Wide container - prefer vertical split (75% chance)
            return random.nextDouble() < 0.25;
        } else if (ratio < 0.67) {
            // Tall container - prefer horizontal split (75% chance)
            return random.nextDouble() < 0.75;
        } else {
            // Square-ish - random
            return random.nextBoolean();
        }
    }

    // ==================== LEAF COLLECTION ====================

    /**
     * Collects all leaf containers iteratively.
     */
    private List<Container> collectLeavesIterative(Container root) {
        List<Container> leaves = new ArrayList<>();
        Deque<Container> stack = new ArrayDeque<>();
        stack.push(root);

        while (!stack.isEmpty()) {
            Container c = stack.pop();
            if (c.left == null && c.right == null) {
                leaves.add(c);
            } else {
                if (c.right != null) stack.push(c.right);
                if (c.left != null) stack.push(c.left);
            }
        }

        return leaves;
    }

    // ==================== ROOM PLACEMENT ====================

    /**
     * Places a room inside a container with padding.
     * Room size is randomized based on RoomSizeSpec.
     */
    private Room placeRoomInContainer(Container container, RoomSizeSpec spec,
                                       int wallThickness, Random random) {
        int padding = wallThickness + 1;

        int maxRoomW = container.width - padding * 2;
        int maxRoomD = container.depth - padding * 2;

        // Ensure minimum room size
        if (maxRoomW < 3 || maxRoomD < 3) {
            // Container too small, use maximum available space
            maxRoomW = Math.max(3, container.width - 2);
            maxRoomD = Math.max(3, container.depth - 2);
        }

        // Randomize room size within constraints
        int roomW = Math.min(maxRoomW, spec.randomWidth(random));
        int roomD = Math.min(maxRoomD, spec.randomDepth(random));

        roomW = Math.max(3, roomW); // Minimum 3x3 for interior space
        roomD = Math.max(3, roomD);

        // Randomize room position within container
        int maxOffsetX = container.width - roomW - 1;
        int maxOffsetZ = container.depth - roomD - 1;

        int offsetX = maxOffsetX > 1 ? 1 + random.nextInt(maxOffsetX - 1) : 1;
        int offsetZ = maxOffsetZ > 1 ? 1 + random.nextInt(maxOffsetZ - 1) : 1;

        return new Room(container.x + offsetX, container.z + offsetZ, roomW, roomD);
    }

    // Room and corridor carving methods extracted to BSPDungeonCarver.java


    private Room findRoomInContainer(Container container) {
        if (container.room != null) {
            return container.room;
        }
        if (container.left != null) {
            Room room = findRoomInContainer(container.left);
            if (room != null) return room;
        }
        if (container.right != null) {
            return findRoomInContainer(container.right);
        }
        return null;
    }

    // ==================== INNER CLASSES ====================

    /**
     * BSP Container node (lightweight).
     */
    private static class Container {
        final int x, z, width, depth;
        Container left, right;
        Room room;

        Container(int x, int z, int width, int depth, Container parent) {
            this.x = x;
            this.z = z;
            this.width = width;
            this.depth = depth;
        }
    }

    /**
     * Records a sibling connection for corridor generation.
     * This is the "Sibling Connect Trick" - we only connect siblings,
     * which guarantees no spaghetti corridors crossing randomly.
     */
    private static class SiblingConnection {
        final Container left;
        final Container right;

        SiblingConnection(Container left, Container right) {
            this.left = left;
            this.right = right;
        }
    }
}

