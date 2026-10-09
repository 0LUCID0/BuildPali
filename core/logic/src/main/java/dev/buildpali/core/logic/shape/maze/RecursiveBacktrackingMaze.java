package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;

import java.util.*;

/**
 * Grid-based maze generator that uses pluggable MazeStrategy.
 *
 * Supports multiple algorithms via Strategy Pattern:
 * - Recursive Backtracking (DFS) - default
 * - Prim's Algorithm
 * - Recursive Division
 * - Growing Tree
 * - Kruskal's Algorithm
 * - Eller's Algorithm
 *
 * Optimizations:
 * - Uses BitSet for memory efficiency
 * - Pre-allocated direction arrays
 * - Lazy block position generation
 */
public class RecursiveBacktrackingMaze implements MazeAlgorithm {

    // Strategy to use for grid generation (default: DFS)
    private MazeStrategy strategy;

    /** Doorway width between rooms; 0 for the usual (2, or the room if narrower). */
    private int doorWidth = 0;

    /** Sets the doorway width between rooms (kept within the room); 0 for the usual. */
    public void setDoorWidth(int doorWidth) {
        this.doorWidth = Math.max(0, doorWidth);
    }

    public RecursiveBacktrackingMaze() {
        this.strategy = new RecursiveBacktrackingStrategy();
    }

    public RecursiveBacktrackingMaze(MazeStrategy strategy) {
        this.strategy = strategy != null ? strategy : new RecursiveBacktrackingStrategy();
    }

    public RecursiveBacktrackingMaze(String strategyId) {
        this.strategy = MazeStrategyFactory.get(strategyId);
    }

    public void setStrategy(MazeStrategy strategy) {
        this.strategy = strategy;
    }

    public void setStrategy(String strategyId) {
        this.strategy = MazeStrategyFactory.get(strategyId);
    }

    public MazeStrategy getStrategy() {
        return strategy;
    }

    @Override
    public String getAlgorithmId() {
        return strategy != null ? strategy.getId() : "backtracker";
    }

    @Override
    public MazeResult generate(int minX, int minY, int minZ,
                               int maxX, int maxY, int maxZ,
                               RoomSizeSpec spec, int wallThickness, Random random) {

        int regionWidth = maxX - minX + 1;
        int regionDepth = maxZ - minZ + 1;
        int height = maxY - minY + 1;

        // Cell size = room size + wall thickness
        int roomWidth = spec.isFixed() ? spec.getFixedWidth() : spec.getMinWidth();
        int roomDepth = spec.isFixed() ? spec.getFixedDepth() : spec.getMinDepth();
        int cellWidth = roomWidth + wallThickness;
        int cellDepth = roomDepth + wallThickness;

        // Calculate grid dimensions: a wall border on the west and north too (each cell owns only its east and south
        // walls, so without it the rooms along those two sides stood open to the outside)
        int gridW = Math.max(2, (regionWidth - wallThickness) / cellWidth);
        int gridH = Math.max(2, (regionDepth - wallThickness) / cellDepth);

        // Generate maze grid using strategy
        MazeStrategy.MazeGrid mazeGrid = strategy.generate(gridW, gridH, random);

        // Generate block positions from wall data
        int actualWidth = wallThickness + gridW * cellWidth;
        int actualDepth = wallThickness + gridH * cellDepth;
        // centred in the selection: what does not divide into cells is split between the two sides
        minX += Math.max(0, (regionWidth - actualWidth) / 2);
        minZ += Math.max(0, (regionDepth - actualDepth) / 2);
        int doorH = doorWidth > 0 ? Math.min(doorWidth, roomDepth) : Math.min(2, roomDepth);
        int doorV = doorWidth > 0 ? Math.min(doorWidth, roomWidth) : Math.min(2, roomWidth);

        // Use BitSet for wall grid (memory efficient)
        BitSet isWall = new BitSet(actualWidth * actualDepth);
        isWall.set(0, actualWidth * actualDepth); // All walls initially

        List<Room> rooms = new ArrayList<>(gridW * gridH);

        // Carve out rooms and passages
        for (int gx = 0; gx < gridW; gx++) {
            for (int gz = 0; gz < gridH; gz++) {
                int roomStartX = wallThickness + gx * cellWidth;
                int roomStartZ = wallThickness + gz * cellDepth;

                // Carve room interior
                MazeUtils.carveRoom(isWall, roomStartX, roomStartZ, roomWidth, roomDepth, actualDepth);

                rooms.add(new Room(minX + roomStartX, minZ + roomStartZ, roomWidth, roomDepth));

                // Carve passages through removed walls
                // 오른쪽 벽 제거 (수평 복도)
                if (!mazeGrid.hasRightWall(gx, gz) && gx < gridW - 1) {
                    int passageX = roomStartX + roomWidth;
                    int roomCenterZ = roomStartZ + (roomDepth - 1) / 2;
                    int passageWidth = doorH;
                    int passageStartZ = roomStartZ + (roomDepth - passageWidth) / 2;

                    for (int t = 0; t < wallThickness; t++) {
                        int px = passageX + t;
                        for (int pw = 0; pw < passageWidth; pw++) {
                            int pz = passageStartZ + pw;
                            if (px < actualWidth && pz >= 0 && pz < actualDepth) {
                                isWall.clear(px * actualDepth + pz);
                            }
                        }
                    }
                }

                // 아래쪽 벽 제거 (수직 복도)
                if (!mazeGrid.hasBottomWall(gx, gz) && gz < gridH - 1) {
                    int roomCenterX = roomStartX + (roomWidth - 1) / 2;
                    int passageZ = roomStartZ + roomDepth;
                    int passageWidth = doorV;
                    int passageStartX = roomStartX + (roomWidth - passageWidth) / 2;

                    for (int t = 0; t < wallThickness; t++) {
                        int pz = passageZ + t;
                        for (int pw = 0; pw < passageWidth; pw++) {
                            int px = passageStartX + pw;
                            if (px >= 0 && px < actualWidth && pz < actualDepth) {
                                isWall.clear(px * actualDepth + pz);
                            }
                        }
                    }
                }
            }
        }

        // Convert to block positions
        int estimatedWalls = isWall.cardinality() * height;
        List<BlockPos3i> wallPositions = new ArrayList<>(estimatedWalls);
        List<BlockPos3i> floorPositions = new ArrayList<>((actualWidth * actualDepth - isWall.cardinality()));

        for (int x = 0; x < actualWidth && minX + x <= maxX; x++) {
            for (int z = 0; z < actualDepth && minZ + z <= maxZ; z++) {
                if (isWall.get(x * actualDepth + z)) {
                    for (int y = 0; y < height; y++) {
                        wallPositions.add(BlockPos3i.of(minX + x, minY + y, minZ + z));
                    }
                } else {
                    floorPositions.add(BlockPos3i.of(minX + x, minY, minZ + z));
                }
            }
        }

        MazeResult result = new MazeResult(wallPositions, floorPositions, new ArrayList<>(), rooms);

        // 크기가 랜덤 범위에서 고정으로 변환된 경우 표시
        boolean wasAdjusted = spec.isRandom();
        result.withActualSize(roomWidth, roomDepth, spec.toString(), wasAdjusted);

        // 복도 폭 정보
        int hCorridorWidth = doorH;
        int vCorridorWidth = doorV;
        result.withActualCorridorWidth(hCorridorWidth, vCorridorWidth);

        return result;
    }
}

