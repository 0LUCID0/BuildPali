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
            carveRoomInterior(room, regionWidth, regionDepth, isFloor, isRoomInterior);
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
                long key = createCorridorKey(leftRoom, rightRoom);
                if (!carvedCorridors.contains(key)) {
                    carvedCorridors.add(key);

                    int horizontalWidth, verticalWidth;

                    if (useAutoCorridorWidth) {
                        // 자동 계산: 수평/수직 복도 폭을 방 크기에 따라 별도 계산
                        int[] widths = calculateCorridorWidths(leftRoom, rightRoom);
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

                    carveCorridor(leftRoom, rightRoom, horizontalWidth, verticalWidth,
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
            createDoorways(room, regionWidth, regionDepth, isFloor);
        }

        // ========== 8. GENERATE WALL POSITIONS ==========
        List<BlockPos3i> wallPositions = new ArrayList<>();
        List<BlockPos3i> floorPositions = new ArrayList<>();

        for (int x = 0; x < regionWidth; x++) {
            for (int z = 0; z < regionDepth; z++) {
                int idx = x * regionDepth + z;

                if (isFloor.get(idx)) {
                    floorPositions.add(BlockPos3i.of(minX + x, minY, minZ + z));
                } else if (isAdjacentToFloor(x, z, regionWidth, regionDepth, isFloor)) {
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

    // ==================== ROOM CARVING ====================

    /**
     * Carves room interior (excluding 1-block wall border).
     */
    private void carveRoomInterior(Room room, int regionWidth, int regionDepth,
                                   BitSet isFloor, BitSet isRoomInterior) {
        // Only mark interior (1 block inside walls)
        for (int x = room.x + 1; x < room.x + room.width - 1; x++) {
            for (int z = room.z + 1; z < room.z + room.depth - 1; z++) {
                if (x >= 0 && x < regionWidth && z >= 0 && z < regionDepth) {
                    int idx = x * regionDepth + z;
                    isFloor.set(idx);
                    isRoomInterior.set(idx);
                }
            }
        }
    }

    // ==================== CORRIDOR WIDTH CALCULATION ====================

    /**
     * Calculates corridor widths for both horizontal and vertical segments.
     * For rectangular rooms, horizontal corridors use room width, vertical use depth.
     *
     * Returns int[2]: [horizontalWidth, verticalWidth]
     */
    private int[] calculateCorridorWidths(Room a, Room b) {
        // 수평 복도 (X축 이동): 방의 depth(Z크기)를 기준으로
        int hDepthA = Math.max(1, a.depth - 2);
        int hDepthB = Math.max(1, b.depth - 2);
        int hMinDim = Math.min(hDepthA, hDepthB);
        int horizontalWidth = calculateWidthFromDimension(hMinDim);

        // 수직 복도 (Z축 이동): 방의 width(X크기)를 기준으로
        int vWidthA = Math.max(1, a.width - 2);
        int vWidthB = Math.max(1, b.width - 2);
        int vMinDim = Math.min(vWidthA, vWidthB);
        int verticalWidth = calculateWidthFromDimension(vMinDim);

        return new int[]{horizontalWidth, verticalWidth};
    }

    /**
     * Calculates corridor width from a single dimension.
     * More conservative values to prevent overly wide corridors.
     */
    private int calculateWidthFromDimension(int dimension) {
        if (dimension <= 4) {
            return 1;  // Small rooms: narrow passage (1 block)
        } else if (dimension <= 7) {
            return 2;  // Medium rooms: standard corridor (2 blocks)
        } else if (dimension <= 12) {
            return 3;  // Large rooms: wide corridor (3 blocks)
        } else {
            return 4;  // Huge rooms: grand hallway (4 blocks)
        }
    }

    

    // ==================== CORRIDOR CARVING ====================

    /**
     * Carves an L-shaped corridor between two rooms.
     * Uses separate widths for horizontal and vertical segments.
     * Connects room centers, avoiding room interiors.
     *
     * @param horizontalWidth width for X-axis movement (based on room depth)
     * @param verticalWidth width for Z-axis movement (based on room width)
     */
    private void carveCorridor(Room from, Room to, int horizontalWidth, int verticalWidth,
                               int regionWidth, int regionDepth,
                               BitSet isFloor, BitSet isRoomInterior) {
        int x1 = from.centerX;
        int z1 = from.centerZ;
        int x2 = to.centerX;
        int z2 = to.centerZ;

        // L-shaped corridor: horizontal first, then vertical
        // Horizontal segment (X축 이동) - 수평 복도 폭 사용
        int startX = Math.min(x1, x2);
        int endX = Math.max(x1, x2);
        int hOffset = horizontalWidth / 2; // 중앙 기준 오프셋
        for (int x = startX; x <= endX; x++) {
            // 정확히 horizontalWidth 블록만 생성
            for (int i = 0; i < horizontalWidth; i++) {
                int z = z1 - hOffset + i;
                if (x >= 0 && x < regionWidth && z >= 0 && z < regionDepth) {
                    int idx = x * regionDepth + z;
                    if (!isRoomInterior.get(idx)) {
                        isFloor.set(idx);
                    }
                }
            }
        }

        // Vertical segment (Z축 이동) - 수직 복도 폭 사용
        int startZ = Math.min(z1, z2);
        int endZ = Math.max(z1, z2);
        int vOffset = verticalWidth / 2;
        for (int z = startZ; z <= endZ; z++) {
            // 정확히 verticalWidth 블록만 생성
            for (int i = 0; i < verticalWidth; i++) {
                int x = x2 - vOffset + i;
                if (x >= 0 && x < regionWidth && z >= 0 && z < regionDepth) {
                    int idx = x * regionDepth + z;
                    if (!isRoomInterior.get(idx)) {
                        isFloor.set(idx);
                    }
                }
            }
        }
    }

    // ==================== DOORWAY CREATION ====================

    /**
     * Creates doorways where corridors meet room walls.
     */
    private void createDoorways(Room room, int regionWidth, int regionDepth, BitSet isFloor) {
        // North wall (z = room.z)
        for (int x = room.x + 1; x < room.x + room.width - 1; x++) {
            int z = room.z;
            if (isValidPos(x, z - 1, regionWidth, regionDepth) &&
                isFloor.get(x * regionDepth + (z - 1))) {
                isFloor.set(x * regionDepth + z);
            }
        }

        // South wall (z = room.z + room.depth - 1)
        for (int x = room.x + 1; x < room.x + room.width - 1; x++) {
            int z = room.z + room.depth - 1;
            if (isValidPos(x, z + 1, regionWidth, regionDepth) &&
                isFloor.get(x * regionDepth + (z + 1))) {
                isFloor.set(x * regionDepth + z);
            }
        }

        // West wall (x = room.x)
        for (int z = room.z + 1; z < room.z + room.depth - 1; z++) {
            int x = room.x;
            if (isValidPos(x - 1, z, regionWidth, regionDepth) &&
                isFloor.get((x - 1) * regionDepth + z)) {
                isFloor.set(x * regionDepth + z);
            }
        }

        // East wall (x = room.x + room.width - 1)
        for (int z = room.z + 1; z < room.z + room.depth - 1; z++) {
            int x = room.x + room.width - 1;
            if (isValidPos(x + 1, z, regionWidth, regionDepth) &&
                isFloor.get((x + 1) * regionDepth + z)) {
                isFloor.set(x * regionDepth + z);
            }
        }
    }

    // ==================== UTILITY METHODS ====================

    private boolean isValidPos(int x, int z, int width, int depth) {
        return x >= 0 && x < width && z >= 0 && z < depth;
    }

    private boolean isAdjacentToFloor(int x, int z, int width, int depth, BitSet isFloor) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int nx = x + dx;
                int nz = z + dz;
                if (nx >= 0 && nx < width && nz >= 0 && nz < depth) {
                    if (isFloor.get(nx * depth + nz)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private long createCorridorKey(Room a, Room b) {
        int idA = a.x * 10000 + a.z;
        int idB = b.x * 10000 + b.z;
        return Math.min(idA, idB) * 100000000L + Math.max(idA, idB);
    }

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

