package dev.buildpali.core.logic.shape.maze;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import dev.buildpali.api.math.MathUtil;


/**
 * Detects and manages multiple entry/exit points for maze generation.
 *
 * <p>This class implements the "Swiss Cheese" strategy for handling
 * multiple maze entrances:
 * <ol>
 *   <li>Scan the entire perimeter to find ALL valid connection points</li>
 *   <li>Carve outer walls at each connection point BEFORE internal maze generation</li>
 *   <li>Use one connection point as the start node for the algorithm</li>
 * </ol>
 *
 * <h2>Connectivity Guarantee</h2>
 * <p>Since Recursive Backtracker generates a <b>Spanning Tree</b> (visits every cell
 * exactly once without loops), connectivity between all entry points is mathematically
 * guaranteed. No pathfinding is needed - by opening walls at points A, B, and C,
 * paths from A to B and A to C will naturally exist inside the maze.</p>
 *
 * @author BuildPali
 */
public class SmartEntryDetector {

    /**
     * Represents a point on the maze grid.
     */
    public static final class GridPoint {
        private final int x;
        private final int z;
        private final Direction perimeterSide;

        public GridPoint(int x, int z, Direction side) {
            this.x = x;
            this.z = z;
            this.perimeterSide = side;
        }

        public int getX() { return x; }
        public int getZ() { return z; }
        public Direction getPerimeterSide() { return perimeterSide; }

        /**
         * Gets the adjacent cell inside the maze (one step inward from perimeter).
         */
        public GridPoint getInnerCell() {
            switch (perimeterSide) {
                case NORTH: return new GridPoint(x, z + 1, perimeterSide);
                case SOUTH: return new GridPoint(x, z - 1, perimeterSide);
                case EAST:  return new GridPoint(x - 1, z, perimeterSide);
                case WEST:  return new GridPoint(x + 1, z, perimeterSide);
                default:    return this;
            }
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof GridPoint)) return false;
            GridPoint that = (GridPoint) o;
            return x == that.x && z == that.z;
        }

        @Override
        public int hashCode() {
            return 31 * x + z;
        }

        @Override
        public String toString() {
            return String.format("GridPoint(%d, %d, %s)", x, z, perimeterSide);
        }
    }

    /**
     * Cardinal directions for perimeter scanning.
     */
    public enum Direction {
        NORTH(0, -1),  // -Z
        SOUTH(0, 1),   // +Z
        EAST(1, 0),    // +X
        WEST(-1, 0);   // -X

        private final int dx, dz;

        Direction(int dx, int dz) {
            this.dx = dx;
            this.dz = dz;
        }

        public int getDx() { return dx; }
        public int getDz() { return dz; }
    }

    /**
     * Callback interface for checking if a world position is passable (air).
     */
    @FunctionalInterface
    public interface PassabilityChecker {
        /**
         * Checks if the block at world coordinates (worldX, worldY, worldZ) is passable.
         * @return true if the block is air or otherwise passable
         */
        boolean isPassable(int worldX, int worldY, int worldZ);
    }

    /**
     * Callback interface for carving (setting to air) blocks in the world.
     */
    @FunctionalInterface
    public interface WallCarver {
        /**
         * Carves (removes) the wall block at world coordinates.
         * Typically sets the block to air.
         */
        void carve(int worldX, int worldY, int worldZ);
    }

    // ========================================================================
    // Instance fields
    // ========================================================================

    private final int gridWidth;
    private final int gridHeight;
    private final int worldOriginX;
    private final int worldOriginY;
    private final int worldOriginZ;
    private final int cellSize;
    private final int wallHeight;

    private final List<GridPoint> connections;
    private GridPoint startNode;

    /**
     * Creates a new SmartEntryDetector.
     *
     * @param gridWidth     maze grid width in cells
     * @param gridHeight    maze grid height in cells (Z-axis)
     * @param worldOriginX  world X coordinate of maze origin
     * @param worldOriginY  world Y coordinate of maze floor
     * @param worldOriginZ  world Z coordinate of maze origin
     * @param cellSize      size of each cell in blocks (typically 1 or 2)
     * @param wallHeight    height of maze walls in blocks
     */
    public SmartEntryDetector(int gridWidth, int gridHeight,
                               int worldOriginX, int worldOriginY, int worldOriginZ,
                               int cellSize, int wallHeight) {
        this.gridWidth = gridWidth;
        this.gridHeight = gridHeight;
        this.worldOriginX = worldOriginX;
        this.worldOriginY = worldOriginY;
        this.worldOriginZ = worldOriginZ;
        this.cellSize = cellSize;
        this.wallHeight = wallHeight;
        this.connections = new ArrayList<>();
        this.startNode = null;
    }

    // ========================================================================
    // 1. Multi-Point Scanning
    // ========================================================================

    /**
     * Scans the entire 1-block perimeter around the maze to detect ALL valid
     * connection points (air/passable blocks).
     *
     * @param checker callback to check if world positions are passable
     */
    public void scanPerimeter(PassabilityChecker checker) {
        connections.clear();

        // Scan North edge (z = -1, all x)
        scanEdge(Direction.NORTH, 0, gridWidth - 1, -1, checker);

        // Scan South edge (z = gridHeight, all x)
        scanEdge(Direction.SOUTH, 0, gridWidth - 1, gridHeight, checker);

        // Scan West edge (x = -1, all z)
        scanEdge(Direction.WEST, -1, 0, gridHeight - 1, checker);

        // Scan East edge (x = gridWidth, all z)
        scanEdge(Direction.EAST, gridWidth, 0, gridHeight - 1, checker);

        // Select start node
        selectStartNode();
    }

    /**
     * Scans a single edge of the perimeter.
     */
    private void scanEdge(Direction side, int fixedOrStartX, int endXorFixedX,
                          int fixedOrStartZ, PassabilityChecker checker) {
        switch (side) {
            case NORTH:
            case SOUTH:
                // Horizontal edge: iterate X, fixed Z
                int z = fixedOrStartZ;
                for (int x = fixedOrStartX; x <= endXorFixedX; x++) {
                    checkAndAddConnection(x, z, side, checker);
                }
                break;
            case WEST:
            case EAST:
                // Vertical edge: fixed X, iterate Z
                int x = fixedOrStartX;
                for (int zi = endXorFixedX; zi <= fixedOrStartZ; zi++) {
                    checkAndAddConnection(x, zi, side, checker);
                }
                break;
        }
    }

    /**
     * Checks if a perimeter position has a passable block outside and adds it.
     */
    private void checkAndAddConnection(int gridX, int gridZ, Direction side,
                                        PassabilityChecker checker) {
        // Convert grid coordinates to world coordinates
        // The perimeter cell is just outside the maze bounds
        int worldX = worldOriginX + gridX * cellSize;
        int worldZ = worldOriginZ + gridZ * cellSize;

        // Check at floor level and one block above (door height)
        boolean passableFloor = checker.isPassable(worldX, worldOriginY, worldZ);
        boolean passableAbove = checker.isPassable(worldX, worldOriginY + 1, worldZ);

        if (passableFloor && passableAbove) {
            connections.add(new GridPoint(gridX, gridZ, side));
        }
    }

    /**
     * Selects the start node for maze generation.
     * Uses the first found connection point, or a random internal cell if none.
     */
    private void selectStartNode() {
        if (!connections.isEmpty()) {
            // Use the first connection's inner cell as start
            GridPoint firstConnection = connections.get(0);
            startNode = firstConnection.getInnerCell();

            // Clamp to valid grid bounds
            startNode = new GridPoint(
                MathUtil.clamp(startNode.getX(), 0, gridWidth - 1),
                MathUtil.clamp(startNode.getZ(), 0, gridHeight - 1),
                firstConnection.getPerimeterSide()
            );
        } else {
            // Fallback: center of maze
            startNode = new GridPoint(gridWidth / 2, gridHeight / 2, Direction.NORTH);
        }
    }

    // ========================================================================
    // 2. The "Swiss Cheese" Strategy - Outer Wall Carving
    // ========================================================================

    /**
     * Handles multiple entrances by carving the outer wall at EVERY detected
     * connection point. This is the "Swiss Cheese" strategy.
     *
     * <p>This method should be called BEFORE internal maze generation starts.
     * It ensures that even if the maze algorithm ends at a dead-end near the wall,
     * the "door" to the outside is already open.</p>
     *
     * @param carver callback to carve (remove) wall blocks
     */
    public void handleMultipleEntrances(WallCarver carver) {
        for (GridPoint connection : connections) {
            carveOuterWall(connection, carver);
        }
    }

    /**
     * Carves the outer wall blocks at a single connection point.
     * Creates a doorway through the perimeter wall.
     *
     * @param connection the connection point on the perimeter
     * @param carver callback to carve blocks
     */
    private void carveOuterWall(GridPoint connection, WallCarver carver) {
        // Calculate world coordinates for this connection
        int worldX = worldOriginX + connection.getX() * cellSize;
        int worldZ = worldOriginZ + connection.getZ() * cellSize;

        // Carve a doorway: floor level + door height (typically 2 blocks)
        int doorHeight = Math.min(wallHeight, 2);

        // Carve the perimeter wall itself
        for (int y = 0; y < doorHeight; y++) {
            carver.carve(worldX, worldOriginY + y, worldZ);
        }

        // Carve the adjacent wall on the inner side (between perimeter and first passage cell)
        // This ensures connectivity between outside and the maze interior
        int wallX = worldX;
        int wallZ = worldZ;

        switch (connection.getPerimeterSide()) {
            case NORTH:
                wallZ = worldOriginZ; // First row inside
                break;
            case SOUTH:
                wallZ = worldOriginZ + (gridHeight - 1) * cellSize;
                break;
            case WEST:
                wallX = worldOriginX;
                break;
            case EAST:
                wallX = worldOriginX + (gridWidth - 1) * cellSize;
                break;
        }

        for (int y = 0; y < doorHeight; y++) {
            carver.carve(wallX, worldOriginY + y, wallZ);
        }
    }

    // ========================================================================
    // 3. Algorithm Initialization Helpers
    // ========================================================================

    /**
     * Gets the start node for maze generation algorithm.
     * Call after {@link #scanPerimeter(PassabilityChecker)}.
     *
     * @return the selected start node (inner cell adjacent to first connection,
     *         or center if no connections found)
     */
    public GridPoint getStartNode() {
        return startNode;
    }

    /**
     * Gets all detected connection points.
     *
     * @return unmodifiable list of connection points
     */
    public List<GridPoint> getConnections() {
        return Collections.unmodifiableList(connections);
    }

    /**
     * Checks if any connections were detected.
     *
     * @return true if at least one connection point was found
     */
    public boolean hasConnections() {
        return !connections.isEmpty();
    }

    /**
     * Gets the number of detected connection points.
     *
     * @return connection count
     */
    public int getConnectionCount() {
        return connections.size();
    }

    // ========================================================================
    // 4. Coordinate Conversion Utilities
    // ========================================================================

    /**
     * Converts grid coordinates to world coordinates.
     *
     * @param gridX grid X coordinate
     * @param gridZ grid Z coordinate
     * @return array of [worldX, worldY, worldZ]
     */
    public int[] gridToWorld(int gridX, int gridZ) {
        return new int[] {
            worldOriginX + gridX * cellSize,
            worldOriginY,
            worldOriginZ + gridZ * cellSize
        };
    }

    /**
     * Converts world coordinates to grid coordinates.
     *
     * @param worldX world X coordinate
     * @param worldZ world Z coordinate
     * @return array of [gridX, gridZ]
     */
    public int[] worldToGrid(int worldX, int worldZ) {
        return new int[] {
            (worldX - worldOriginX) / cellSize,
            (worldZ - worldOriginZ) / cellSize
        };
    }

    /**
     * Gets grid dimensions.
     *
     * @return array of [width, height]
     */
    public int[] getGridDimensions() {
        return new int[] { gridWidth, gridHeight };
    }

    @Override
    public String toString() {
        return String.format("SmartEntryDetector[grid=%dx%d, connections=%d, start=%s]",
            gridWidth, gridHeight, connections.size(), startNode);
    }
}

