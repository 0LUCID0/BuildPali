/**
 * Package <code>dev.buildpali.api.world</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.world.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link Block}</strong> - Represents a block in the world with its type and properties.
 *   </li>
 *   <li><strong>{@link BlockPos3i}</strong> - Represents a 3D block position with integer coordinates.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>of()</code>, <code>getX()</code>, <code>getY()</code>, <code>getZ()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EntityData}</strong> - Represents entity data including position, type, and NBT data.
 *   </li>
 *   <li><strong>{@link Vector3f}</strong> - Represents a 3D floating-point vector.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>of()</code>, <code>getX()</code>, <code>getY()</code>, <code>getZ()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link Vector3i}</strong> - Represents a 3D integer vector.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>of()</code>, <code>getX()</code>, <code>getY()</code>, <code>getZ()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link WorldView}</strong> - Immutable lightweight reference to a world.  This does NOT provide block-access methods (WorldAccess does that). A WorldView only identifies the world and al...
 *   </li>
 * </ul>
 */
package dev.buildpali.api.world;