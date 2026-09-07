/**
 * Package <code>dev.buildpali.core.logic.edit.brush</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.edit.brush.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BrushRegistryImpl}</strong> - Implementation of BrushRegistry.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>unregister()</code>, <code>get()</code>, <code>getAll()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SphereBrush}</strong> - Simple sphere brush implementation. Modifies all blocks within a sphere radius.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>apply()</code>, <code>getWorld()</code>, <code>getRegion()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.edit.brush;