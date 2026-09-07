/**
 * Package <code>dev.buildpali.api.maze</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.maze.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link MazeConfig}</strong> - Immutable high-level configuration for maze generation. MazeConfig describes how large each maze cell should be (in blocks), how thick walls must be, which a...
 *   </li>
 *   <li><strong>{@link MazeGenerator}</strong> - Service Provider Interface for generating maze layouts. A MazeGenerator produces a MazeLayout from the provided MazeConfig. Implementations may use different...
 *   </li>
 *   <li><strong>{@link MazeLayout}</strong> - Represents an abstract 2D maze grid layout.  This interface defines only the logical maze structure: walls vs. passages, expressed on a cell-based grid. It d...
 *   </li>
 *   <li><strong>{@link MazeMaterialPalette}</strong> - Immutable value object defining the block palette used when materializing a maze layout into the world. A MazeMaterialPalette specifies which blocks are used...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getWallBlock()</code>, <code>getFloorBlock()</code>, <code>getCeilingBlock()</code>, <code>getEntranceBlock()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MazePlacementConfig}</strong> - Immutable value object describing how a generated MazeLayout should be placed into the world. A MazePlacementConfig contains: - The target region for placeme...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getTargetRegion()</code>, <code>getBaseY()</code>, <code>getTransform()</code>, <code>getPalette()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.api.maze;