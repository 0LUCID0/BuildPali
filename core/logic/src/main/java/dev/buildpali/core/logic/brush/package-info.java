/**
 * Package <code>dev.buildpali.core.logic.brush</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.brush.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AbstractBrush}</strong> - Base brush with common size handling.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getSize()</code>, <code>setSize()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BrushManager}</strong> - Manages brush bindings and brush tool instances for players.  BrushManager handles:     Binding brushes to specific items   Per-player brush configurations  ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getPlayerId()</code>, <code>getItemId()</code>, <code>getBrush()</code>, <code>getCreatedAt()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BrushTool}</strong> - Interface for brush tools that can be applied to the world.  A brush defines how blocks are modified when a player uses a brush tool. Different brush impleme...
 *   </li>
 *   <li><strong>{@link ButcherBrush}</strong> - Butcher brush - kills hostile mobs in radius
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getBrushId()</code>, <code>getDisplayName()</code>, <code>apply()</code>, <code>getEstimatedBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ClipboardBrush}</strong> - Clipboard brush - pastes the player's clipboard at the target location.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getBrushId()</code>, <code>getDisplayName()</code>, <code>apply()</code>, <code>getEstimatedBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CylinderBrush}</strong> - Cylinder brush - fills blocks in a cylindrical shape.  Creates a vertical cylinder centered at the target position. Supports both solid and hollow modes.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getBrushId()</code>, <code>getDisplayName()</code>, <code>apply()</code>, <code>getEstimatedBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ErosionBrush}</strong> - Erosion brush - simulates terrain erosion by lowering terrain and removing loose blocks. Creates natural-looking valleys and worn surfaces.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getBrushId()</code>, <code>getDisplayName()</code>, <code>apply()</code>, <code>getEstimatedBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ExtinguishBrush}</strong> - Extinguish brush — removes fire blocks (minecraft:fire, minecraft:soul_fire) within the given radius.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FillBrush}</strong> - Fill brush — fills depressions/holes below the surface within the radius. Works column by column: scans downward from the surface to fill air pockets up to d...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GradientBrush}</strong> - Gradient brush - creates smooth transitions between blocks based on distance. Closer to center = block1, farther = block2.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getBrushId()</code>, <code>getDisplayName()</code>, <code>apply()</code>, <code>getEstimatedBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GravityBrush}</strong> - Gravity brush - simulates gravity by moving floating blocks down
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getBrushId()</code>, <code>getDisplayName()</code>, <code>apply()</code>, <code>getEstimatedBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link LayerBrush}</strong> - Layer brush — paints the terrain surface with depth-based block layers. Simulates natural strata: top layer, sub-surface layer(s), base layer.  Depth 0 (surf...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link LineBrush}</strong> - Line brush — draws a straight line between two application points.   Usage:     Right-click position A → stored as start, nothing placed.   Right-click posit...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>apply()</code>, <code>clearStart()</code>, <code>hasStart()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link NoiseBrush}</strong> - Noise brush — deforms the terrain surface using value noise. Raises/lowers blocks within the radius by a noise-driven amount.  Type parameter selects the noi...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RaiseBrush}</strong> - Raise/Lower brush - raises or lowers terrain height. Positive amount raises, negative lowers.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getBrushId()</code>, <code>getDisplayName()</code>, <code>apply()</code>, <code>getEstimatedBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RayTraceResult}</strong> - Result of a ray trace operation. Contains the target block position and the face that was hit.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>miss()</code>, <code>block()</code>, <code>outOfBounds()</code>, <code>getType()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RayTraceUtils}</strong> - Server-side ray tracing utilities for brush operations.  Performs custom ray tracing without relying on client-side hit results, ensuring consistent behavior...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getLookDirection()</code>, <code>getEyeHeight()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ScatterBrush}</strong> - Scatter brush — randomly places a block on exposed surfaces within the radius. Useful for scattering decoration blocks (flowers, ore, gravel patches, etc.).
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SmoothBrush}</strong> - Smooth brush - smooths terrain in the target area. Averages the height of blocks within the radius.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getBrushId()</code>, <code>getDisplayName()</code>, <code>apply()</code>, <code>getEstimatedBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SnowBrush}</strong> - Snow brush — places a snow layer (minecraft:snow) on top of exposed surfaces within the brush radius.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SphereBrush}</strong> - Sphere brush - fills blocks within a spherical radius.  Creates a sphere of blocks centered at the target position. Supports both solid and hollow modes.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getBrushId()</code>, <code>getDisplayName()</code>, <code>apply()</code>, <code>getEstimatedBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SplatterBrush}</strong> - Splatter brush - randomly places blocks with decreasing probability from center. Creates natural, organic-looking patterns.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getBrushId()</code>, <code>getDisplayName()</code>, <code>apply()</code>, <code>getEstimatedBlockCount()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TextureBrush}</strong> - Texture brush — places different blocks based on the surface slope angle. Flat surfaces get one block, steep/vertical surfaces get another.    slope ≤ slopeC...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>apply()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.brush;