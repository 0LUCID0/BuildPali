/**
 * Package <code>dev.buildpali.core.logic.object</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.object.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link VoxelObjectBaker}</strong> - Translates a VoxelObject and its Transform3d into absolute world position block entries for baking/committing.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>bakeToWorld()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VoxelObjectExtractor}</strong> - Extracts block entries from region bounds and creates a VoxelObject with calculated center pivot.
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.object;