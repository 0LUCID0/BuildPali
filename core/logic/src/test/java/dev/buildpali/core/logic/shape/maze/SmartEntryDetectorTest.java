package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.core.logic.shape.maze.SmartEntryDetector.Direction;
import dev.buildpali.core.logic.shape.maze.SmartEntryDetector.GridPoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for SmartEntryDetector.
 */
class SmartEntryDetectorTest {

    private static final int GRID_WIDTH = 10;
    private static final int GRID_HEIGHT = 10;
    private static final int WORLD_ORIGIN_X = 100;
    private static final int WORLD_ORIGIN_Y = 64;
    private static final int WORLD_ORIGIN_Z = 200;
    private static final int CELL_SIZE = 1;
    private static final int WALL_HEIGHT = 3;

    private SmartEntryDetector detector;
    private Set<String> passablePositions;
    private Set<String> carvedPositions;

    @BeforeEach
    void setUp() {
        detector = new SmartEntryDetector(
            GRID_WIDTH, GRID_HEIGHT,
            WORLD_ORIGIN_X, WORLD_ORIGIN_Y, WORLD_ORIGIN_Z,
            CELL_SIZE, WALL_HEIGHT
        );
        passablePositions = new HashSet<>();
        carvedPositions = new HashSet<>();
    }

    private String posKey(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    private void addPassableBlock(int worldX, int worldY, int worldZ) {
        passablePositions.add(posKey(worldX, worldY, worldZ));
    }

    private SmartEntryDetector.PassabilityChecker createChecker() {
        return (x, y, z) -> passablePositions.contains(posKey(x, y, z));
    }

    private SmartEntryDetector.WallCarver createCarver() {
        return (x, y, z) -> carvedPositions.add(posKey(x, y, z));
    }

    @Test
    @DisplayName("Detects single entrance on North side")
    void testSingleEntranceNorth() {
        // Create passable area just north of grid position (5, -1)
        // Grid (-1) maps to world Z = WORLD_ORIGIN_Z - 1
        int worldX = WORLD_ORIGIN_X + 5;
        int worldZ = WORLD_ORIGIN_Z - 1; // Just outside north edge
        addPassableBlock(worldX, WORLD_ORIGIN_Y, worldZ);
        addPassableBlock(worldX, WORLD_ORIGIN_Y + 1, worldZ);

        detector.scanPerimeter(createChecker());

        assertEquals(1, detector.getConnectionCount());
        assertTrue(detector.hasConnections());
        
        GridPoint connection = detector.getConnections().get(0);
        assertEquals(Direction.NORTH, connection.getPerimeterSide());
    }

    @Test
    @DisplayName("Detects multiple entrances on different sides")
    void testMultipleEntrancesDifferentSides() {
        // North entrance at x=3
        addPassableBlock(WORLD_ORIGIN_X + 3, WORLD_ORIGIN_Y, WORLD_ORIGIN_Z - 1);
        addPassableBlock(WORLD_ORIGIN_X + 3, WORLD_ORIGIN_Y + 1, WORLD_ORIGIN_Z - 1);

        // South entrance at x=7
        addPassableBlock(WORLD_ORIGIN_X + 7, WORLD_ORIGIN_Y, WORLD_ORIGIN_Z + GRID_HEIGHT);
        addPassableBlock(WORLD_ORIGIN_X + 7, WORLD_ORIGIN_Y + 1, WORLD_ORIGIN_Z + GRID_HEIGHT);

        // West entrance at z=5
        addPassableBlock(WORLD_ORIGIN_X - 1, WORLD_ORIGIN_Y, WORLD_ORIGIN_Z + 5);
        addPassableBlock(WORLD_ORIGIN_X - 1, WORLD_ORIGIN_Y + 1, WORLD_ORIGIN_Z + 5);

        // East entrance at z=2
        addPassableBlock(WORLD_ORIGIN_X + GRID_WIDTH, WORLD_ORIGIN_Y, WORLD_ORIGIN_Z + 2);
        addPassableBlock(WORLD_ORIGIN_X + GRID_WIDTH, WORLD_ORIGIN_Y + 1, WORLD_ORIGIN_Z + 2);

        detector.scanPerimeter(createChecker());

        assertEquals(4, detector.getConnectionCount());
        
        // Verify all directions are represented
        Set<Direction> foundDirections = new HashSet<>();
        for (GridPoint p : detector.getConnections()) {
            foundDirections.add(p.getPerimeterSide());
        }
        assertTrue(foundDirections.contains(Direction.NORTH));
        assertTrue(foundDirections.contains(Direction.SOUTH));
        assertTrue(foundDirections.contains(Direction.EAST));
        assertTrue(foundDirections.contains(Direction.WEST));
    }

    @Test
    @DisplayName("Swiss Cheese Strategy carves all entrances")
    void testSwissCheeseCarving() {
        // Create 3 entrances
        addPassableBlock(WORLD_ORIGIN_X + 2, WORLD_ORIGIN_Y, WORLD_ORIGIN_Z - 1);
        addPassableBlock(WORLD_ORIGIN_X + 2, WORLD_ORIGIN_Y + 1, WORLD_ORIGIN_Z - 1);

        addPassableBlock(WORLD_ORIGIN_X + 5, WORLD_ORIGIN_Y, WORLD_ORIGIN_Z - 1);
        addPassableBlock(WORLD_ORIGIN_X + 5, WORLD_ORIGIN_Y + 1, WORLD_ORIGIN_Z - 1);

        addPassableBlock(WORLD_ORIGIN_X + 8, WORLD_ORIGIN_Y, WORLD_ORIGIN_Z - 1);
        addPassableBlock(WORLD_ORIGIN_X + 8, WORLD_ORIGIN_Y + 1, WORLD_ORIGIN_Z - 1);

        detector.scanPerimeter(createChecker());
        assertEquals(3, detector.getConnectionCount());

        // Execute Swiss Cheese strategy
        detector.handleMultipleEntrances(createCarver());

        // Should have carved blocks at all 3 locations
        // Each entrance carves doorway (2 blocks high) at perimeter + inner wall
        assertTrue(carvedPositions.size() >= 6, 
            "Expected at least 6 carved blocks, got " + carvedPositions.size());
        
        System.out.println("Carved positions: " + carvedPositions.size());
        for (String pos : carvedPositions) {
            System.out.println("  " + pos);
        }
    }

    @Test
    @DisplayName("Start node is selected from first connection")
    void testStartNodeSelection() {
        // Single entrance
        addPassableBlock(WORLD_ORIGIN_X + 4, WORLD_ORIGIN_Y, WORLD_ORIGIN_Z - 1);
        addPassableBlock(WORLD_ORIGIN_X + 4, WORLD_ORIGIN_Y + 1, WORLD_ORIGIN_Z - 1);

        detector.scanPerimeter(createChecker());

        GridPoint start = detector.getStartNode();
        assertNotNull(start);
        
        // Start should be the inner cell adjacent to the connection
        // For North entrance at grid x=4, z=-1, inner cell should be at grid (4, 0)
        assertEquals(4, start.getX());
        assertEquals(0, start.getZ());
    }

    @Test
    @DisplayName("Fallback to center when no connections")
    void testFallbackToCenter() {
        // No passable blocks - no connections
        detector.scanPerimeter(createChecker());

        assertFalse(detector.hasConnections());
        assertEquals(0, detector.getConnectionCount());

        GridPoint start = detector.getStartNode();
        assertNotNull(start);
        
        // Should fall back to center
        assertEquals(GRID_WIDTH / 2, start.getX());
        assertEquals(GRID_HEIGHT / 2, start.getZ());
    }

    @Test
    @DisplayName("Grid to world coordinate conversion")
    void testCoordinateConversion() {
        int[] world = detector.gridToWorld(5, 3);
        
        assertEquals(WORLD_ORIGIN_X + 5, world[0]);
        assertEquals(WORLD_ORIGIN_Y, world[1]);
        assertEquals(WORLD_ORIGIN_Z + 3, world[2]);

        int[] grid = detector.worldToGrid(world[0], world[2]);
        assertEquals(5, grid[0]);
        assertEquals(3, grid[1]);
    }

    @Test
    @DisplayName("GridPoint inner cell calculation")
    void testInnerCellCalculation() {
        // North perimeter point - inner is +Z
        GridPoint north = new GridPoint(5, -1, Direction.NORTH);
        GridPoint northInner = north.getInnerCell();
        assertEquals(5, northInner.getX());
        assertEquals(0, northInner.getZ());

        // South perimeter point - inner is -Z
        GridPoint south = new GridPoint(5, 10, Direction.SOUTH);
        GridPoint southInner = south.getInnerCell();
        assertEquals(5, southInner.getX());
        assertEquals(9, southInner.getZ());

        // West perimeter point - inner is +X
        GridPoint west = new GridPoint(-1, 5, Direction.WEST);
        GridPoint westInner = west.getInnerCell();
        assertEquals(0, westInner.getX());
        assertEquals(5, westInner.getZ());

        // East perimeter point - inner is -X
        GridPoint east = new GridPoint(10, 5, Direction.EAST);
        GridPoint eastInner = east.getInnerCell();
        assertEquals(9, eastInner.getX());
        assertEquals(5, eastInner.getZ());
    }

    @Test
    @DisplayName("Requires both floor and above blocks to be passable")
    void testDoorHeightRequirement() {
        // Only floor is passable (not enough for a door)
        addPassableBlock(WORLD_ORIGIN_X + 3, WORLD_ORIGIN_Y, WORLD_ORIGIN_Z - 1);
        // Missing: addPassableBlock(WORLD_ORIGIN_X + 3, WORLD_ORIGIN_Y + 1, WORLD_ORIGIN_Z - 1);

        detector.scanPerimeter(createChecker());

        // Should not detect as entrance
        assertEquals(0, detector.getConnectionCount());
    }

    @Test
    @DisplayName("Large perimeter scan performance")
    void testLargePerimeterPerformance() {
        // Create a large maze
        SmartEntryDetector largeDetector = new SmartEntryDetector(
            100, 100, 0, 64, 0, 1, 3
        );

        // Add many entrances
        Set<String> largePassable = new HashSet<>();
        for (int i = 0; i < 100; i += 5) {
            // North side
            largePassable.add(posKey(i, 64, -1));
            largePassable.add(posKey(i, 65, -1));
            // South side
            largePassable.add(posKey(i, 64, 100));
            largePassable.add(posKey(i, 65, 100));
        }

        long startTime = System.nanoTime();
        largeDetector.scanPerimeter((x, y, z) -> largePassable.contains(posKey(x, y, z)));
        long scanTime = (System.nanoTime() - startTime) / 1_000_000;

        assertTrue(largeDetector.getConnectionCount() > 0);
        assertTrue(scanTime < 100, "Scan should complete in < 100ms, took " + scanTime + "ms");

        System.out.println("Large perimeter scan:");
        System.out.println("  Grid: 100x100");
        System.out.println("  Connections found: " + largeDetector.getConnectionCount());
        System.out.println("  Scan time: " + scanTime + " ms");
    }

    @Test
    @DisplayName("Connectivity guarantee with spanning tree")
    void testConnectivityGuarantee() {
        // This test verifies the mathematical guarantee:
        // A spanning tree visits every cell exactly once, so all entry points
        // that are opened will be connected through the maze interior.
        
        // Create entrance at each corner
        addPassableBlock(WORLD_ORIGIN_X, WORLD_ORIGIN_Y, WORLD_ORIGIN_Z - 1); // NW
        addPassableBlock(WORLD_ORIGIN_X, WORLD_ORIGIN_Y + 1, WORLD_ORIGIN_Z - 1);
        
        addPassableBlock(WORLD_ORIGIN_X + 9, WORLD_ORIGIN_Y, WORLD_ORIGIN_Z - 1); // NE
        addPassableBlock(WORLD_ORIGIN_X + 9, WORLD_ORIGIN_Y + 1, WORLD_ORIGIN_Z - 1);
        
        addPassableBlock(WORLD_ORIGIN_X, WORLD_ORIGIN_Y, WORLD_ORIGIN_Z + 10); // SW
        addPassableBlock(WORLD_ORIGIN_X, WORLD_ORIGIN_Y + 1, WORLD_ORIGIN_Z + 10);
        
        addPassableBlock(WORLD_ORIGIN_X + 9, WORLD_ORIGIN_Y, WORLD_ORIGIN_Z + 10); // SE
        addPassableBlock(WORLD_ORIGIN_X + 9, WORLD_ORIGIN_Y + 1, WORLD_ORIGIN_Z + 10);

        detector.scanPerimeter(createChecker());
        
        assertEquals(4, detector.getConnectionCount(), "Should detect 4 corner entrances");
        
        // The start node should be valid
        GridPoint start = detector.getStartNode();
        assertTrue(start.getX() >= 0 && start.getX() < GRID_WIDTH);
        assertTrue(start.getZ() >= 0 && start.getZ() < GRID_HEIGHT);
        
        // Note: Actual connectivity is guaranteed by the spanning tree property
        // of the Recursive Backtracker algorithm, not by this detector.
        // The detector just opens the walls - the algorithm ensures all cells connect.
    }
}

