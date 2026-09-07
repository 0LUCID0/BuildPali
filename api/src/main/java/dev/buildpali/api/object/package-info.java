/**
 * Package <code>dev.buildpali.api.object</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.object.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link Transform3d}</strong> - Represents a 3D transformation (offset, rotation angle around Y, scale/extrude).
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>identity()</code>, <code>offset()</code>, <code>rotationY()</code>, <code>scale()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VoxelObject}</strong> - Represents an objectified block assembly with pivot point, relative block matrix, transform metadata, and layer properties.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>id()</code>, <code>name()</code>, <code>pivot()</code>, <code>blocks()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VoxelObjectMetadata}</strong> - Metadata properties for a VoxelObject (Layer name, visibility, lock status, creation time).
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>createDefault()</code>, <code>layerName()</code>, <code>isVisible()</code>, <code>isLocked()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.api.object;