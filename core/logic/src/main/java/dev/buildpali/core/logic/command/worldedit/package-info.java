/**
 * Package <code>dev.buildpali.core.logic.command.worldedit</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.command.worldedit.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BlockProvider}</strong> - Interface for providing block instances by name. Implementations should handle block name resolution (e.g., "stone", "glass").
 *   </li>
 *   <li><strong>{@link CavesSelectionCommand}</strong> - Caves selection command. Usage: caves [density]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CircleShapeCommand}</strong> - Circle shape command. Usage: /bp circle     [axis] [x y z] [h|hollow] Axis: x, y (default), z
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandResult}</strong> - Result of a BuildPali command execution. Contains success status, message, and optional selection update for -s flag.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>isSuccess()</code>, <code>getMessage()</code>, <code>hasSelectionUpdate()</code>, <code>getNewPos1()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ConeShapeCommand}</strong> - Cone shape command. Usage: /bp cone       [x y z] [h|hollow]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CountSelectionCommand}</strong> - Count selection command. Usage: count [block]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CuboidShapeCommand}</strong> - Cuboid shape command. Usage: /bp cuboid         [x y z] [h|hollow]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CylinderShapeCommand}</strong> - Cylinder shape command. Usage: /bp cylinder       [x y z] [h|hollow]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link DeformSelectionCommand}</strong> - Deform selection command. Usage: deform
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link DistrSelectionCommand}</strong> - Distr selection command. Usage: distr
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link DomeShapeCommand}</strong> - Dome shape command. Usage: /bp dome     [direction] [x y z] [h|hollow] Direction: up (default), down, north, south, east, west
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EllipsoidShapeCommand}</strong> - Ellipsoid shape command. Usage: /bp ellipsoid         [x y z] [h|hollow]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FacesSelectionCommand}</strong> - Faces command - creates all 6 faces (surfaces) of the selection. Usage: /bp faces
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FillSelectionCommand}</strong> - Fill selection command (fills selection with pattern). Usage: /bp fill
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GenerateSelectionCommand}</strong> - Generate selection command. Usage: generate
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GreenSelectionCommand}</strong> - Green selection command. Converts surface dirt blocks in selection to grass. Usage: /bp green
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link HollowSelectionCommand}</strong> - Hollow command - removes interior blocks from selection. Usage: /bp hollow [thickness]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link LayersSelectionCommand}</strong> - Layers selection command. Usage: layers
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link LightSelectionCommand}</strong> - Light selection command. Marks the selected region for lighting recalculation. Usage: /bp light
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MazeSelectionCommand}</strong> - Maze selection command. Usage: maze     [wallThick] [-a algo]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MoveSelectionCommand}</strong> - Move selection command. Usage: move   [direction] [-s]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link NaturalizeSelectionCommand}</strong> - Naturalize selection command. Converts surface blocks of selection to grass and dirt. Usage: /bp naturalize
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link NoiseSelectionCommand}</strong> - Noise selection command. Usage: noise   [scale]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link OreSelectionCommand}</strong> - Ore selection command. Usage: ore     [count]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link OverlaySelectionCommand}</strong> - Overlay selection command. Overlays a pattern on top of the surface in selection. Usage: /bp overlay
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PyramidShapeCommand}</strong> - Pyramid shape command. Usage: /bp pyramid     [x y z] [h|hollow]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RemapSelectionCommand}</strong> - Remap command - replaces material-based block variants. Usage: /bp remap     Example: /bp remap oak spruce (replaces oak_log, oak_planks, etc. with spruce va...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ReplaceSelectionCommand}</strong> - Replace command - replaces blocks in the selection. Usage: /bp replace
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionCommand}</strong> - Interface for selection-based commands (Set, Fill, Replace, etc.). These commands require a selected region to operate on.
 *   </li>
 *   <li><strong>{@link SelectionCommandContext}</strong> - Context object passed to SelectionCommand implementations. Contains matcher, session, selection info, and other necessary information.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getActiveMask()</code>, <code>getGlobalMask()</code>, <code>getMatcher()</code>, <code>getGroup()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionCommandRegistry}</strong> - Registry for all selection-based commands. Manages command registration and dispatch.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>command</code>, <code>matcher</code></li>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>findCommand()</code>, <code>findCommandWithMatcher()</code>, <code>getAllCommands()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SetSelectionCommand}</strong> - Set command - fills the selection with a pattern. Usage: /bp set
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ShapeCommand}</strong> - Command interface for BuildPali shape commands. All shape commands (sphere, cube, cylinder, etc.) should implement this interface.
 *   </li>
 *   <li><strong>{@link ShapeCommandContext}</strong> - Context object passed to ShapeCommand implementations. Contains matcher, session, and other necessary information for command execution.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getActiveMask()</code>, <code>getGlobalMask()</code>, <code>getMatcher()</code>, <code>getGroup()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ShapeCommandRegistry}</strong> - Registry for all shape commands. Manages command registration and dispatch.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>command</code>, <code>matcher</code></li>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>findCommand()</code>, <code>findCommandWithMatcher()</code>, <code>getAllCommands()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SmoothSelectionCommand}</strong> - Smooth selection command. Smoothes heights of the terrain surface in selection. Usage: /bp smooth [iterations]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SnowSelectionCommand}</strong> - Snow selection command. Places a snow layer on top of surface blocks in selection. Usage: /bp snow
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SphereShapeCommand}</strong> - Sphere shape command. Usage: /bp sphere     [x y z] [h|hollow]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link StackSelectionCommand}</strong> - Stack selection command. Usage: stack   [direction] [-s]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SwapSelectionCommand}</strong> - Swap command - exchanges two block types in the selection. Usage: /bp swap
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ThawSelectionCommand}</strong> - Thaw selection command (melts snow and ice). Usage: /bp thaw
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TorusShapeCommand}</strong> - Torus shape command. Usage: /bp torus       [x y z] [h|hollow]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TreeShapeCommand}</strong> - Tree shape command. Usage: tree   [x y z] [salt]
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link WallsSelectionCommand}</strong> - Walls command - creates walls around selection boundaries. Usage: /bp walls
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getPatternString()</code>, <code>execute()</code>, <code>getUsageMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link WorldEditCommands}</strong> - BuildPali command parser and executor. Supports commands like: /bp sphere stone 10, /bp cylinder glass 5 20 Note: This is NOT WorldEdit - only /bp commands a...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setActiveMask()</code>, <code>setGlobalMask()</code>, <code>setPosition()</code>, <code>setSelection()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link WorldEditCommandsHelper}</strong> - Helper class containing common logic, noise generation, and utility methods for ShapeCommand and SelectionCommand implementations.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>ok()</code>, <code>error()</code>, <code>pattern()</code>, <code>parseSelectionPattern()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.command.worldedit;