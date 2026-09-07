/**
 * Package <code>dev.buildpali.core.logic.shape.maze</code>.
 *
 *
 * <h2>🧭 Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2>📦 Responsibilities</h2>
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.shape.maze.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BSPDungeonMaze}</strong> - Optimized BSP (Binary Space Partitioning) Dungeon Generator. Key Optimizations: 1. ITERATIVE Split - No recursion, uses ArrayDeque for stack safety 2. SIBLIN...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getAlgorithmId()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EllerMazeStrategy}</strong> - Eller's Algorithm Maze Strategy. Generates mazes row by row with minimal memory usage. - Only needs to keep track of one row at a time - Very memory efficien...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getName()</code>, <code>supportsRandomSize()</code>, <code>generate()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GrowingTreeStrategy}</strong> - Growing Tree Maze Strategy. Flexible algorithm that can mimic DFS, Prim's, or hybrid behavior based on cell selection method. - Configurable: newest (like DF...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getName()</code>, <code>supportsRandomSize()</code>, <code>generate()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link KruskalMazeStrategy}</strong> - Kruskal's Algorithm Maze Strategy. Uses Union-Find to create mazes by randomly removing walls that connect different regions. - Very uniform, random appearan...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getName()</code>, <code>supportsRandomSize()</code>, <code>generate()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MazeAlgorithm}</strong> - Interface for maze generation algorithms. Implementations include: - RecursiveBacktrackingMaze (for fixed-size grids) - PrimMaze (alternative for fixed-size)...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>z</code>, <code>depth</code>, <code>centerZ</code></li>
 *       <li><strong>Key Methods:</strong> <code>withActualSize()</code>, <code>withActualCorridorWidth()</code>, <code>getWallPositions()</code>, <code>getFloorPositions()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MazeAlgorithmFactory}</strong> - Factory for selecting maze generation algorithms based on RoomSizeSpec. Uses Strategy Pattern to switch between: - RecursiveBacktrackingMaze (fixed sizes) - ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getAlgorithm()</code>, <code>getByName()</code>, <code>getDefault()</code>, <code>getAvailableAlgorithms()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MazeBlockPlacer}</strong> - Converts a maze layout to block positions for world placement. Handles: - Scaling maze cells to actual block dimensions - Wall height - Inner/outer wall thic...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>wallPositions</code>, <code>floorPositions</code>, <code>totalBlocks</code></li>
 *       <li><strong>Key Methods:</strong> <code>generatePositions()</code>, <code>streamBlocks()</code>, <code>getMazeSize()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MazeConfigImpl}</strong> - Immutable implementation of MazeConfig. Supports various maze generation parameters: - Cell dimensions (room size) - Wall thickness (inner/outer) - Corridor ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getCellWidth()</code>, <code>getCellHeight()</code>, <code>getOuterWallThickness()</code>, <code>getInnerWallThickness()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MazeStrategy}</strong> - Strategy interface for maze generation algorithms. Implementations: - RecursiveBacktrackingStrategy (DFS) - Classic perfect maze - PrimsMazeStrategy - Random...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>width</code>, <code>height</code>, <code>rightWalls</code>, <code>bottomWalls</code></li>
 *       <li><strong>Key Methods:</strong> <code>index()</code>, <code>hasRightWall()</code>, <code>hasBottomWall()</code>, <code>setRightWall()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MazeStrategyFactory}</strong> - Factory for selecting maze generation strategies. Usage: MazeStrategy strategy = MazeStrategyFactory.get("prim"); MazeGrid grid = strategy.generate(width, he...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>get()</code>, <code>getForSpec()</code>, <code>listAll()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MazeUtils}</strong> - Utility class for common maze generation operations.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>center()</code>, <code>manhattanDistance()</code>, <code>packCoords()</code>, <code>unpackX()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PrimsMazeStrategy}</strong> - Prim's Algorithm Maze Strategy. Creates mazes with many short dead ends and complex branching. - Starts from random cell, expands to random frontier - More u...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getName()</code>, <code>supportsRandomSize()</code>, <code>generate()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RecursiveBacktrackerMazeGenerator}</strong> - Maze generator using the Recursive Backtracker (Depth-First Search) algorithm.  This implementation integrates with SmartEntryDetector to automatically detec...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>generate()</code>, <code>getWidth()</code>, <code>getHeight()</code>, <code>isWall()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RecursiveBacktrackingMaze}</strong> - Grid-based maze generator that uses pluggable MazeStrategy. Supports multiple algorithms via Strategy Pattern: - Recursive Backtracking (DFS) - default - Pri...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setStrategy()</code>, <code>getStrategy()</code>, <code>getAlgorithmId()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RecursiveBacktrackingStrategy}</strong> - Recursive Backtracking (DFS) Maze Strategy. Creates perfect mazes with long, winding corridors. - Guaranteed to visit every cell exactly once - No loops (per...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getName()</code>, <code>supportsRandomSize()</code>, <code>generate()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RecursiveDivisionStrategy}</strong> - Recursive Division Maze Strategy. Creates mazes with long straight corridors and perpendicular paths. - Starts with empty space, recursively divides with wal...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getName()</code>, <code>supportsRandomSize()</code>, <code>generate()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RoomSizeSpec}</strong> - Parses and holds room size specifications for maze generation. Supports four input patterns: - Pattern A (Fixed Square): "5" -> Room(5x5) - Pattern B (Fixed ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>withCorridorWidth()</code>, <code>getCorridorWidth()</code>, <code>withForceParityMismatch()</code>, <code>isForceParityMismatch()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SmartEntryDetector}</strong> - Detects and manages multiple entry/exit points for maze generation.  This class implements the "Swiss Cheese" strategy for handling multiple maze entrances: ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getX()</code>, <code>getZ()</code>, <code>getPerimeterSide()</code>, <code>getInnerCell()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UltimateMazeGenerator}</strong> - Ultimate Maze Generator that unifies Classic Grid Mazes and Dungeon layouts. Automatically selects the appropriate algorithm based on input: - Fixed sizes (e...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getAlgorithmInfo()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.shape.maze;