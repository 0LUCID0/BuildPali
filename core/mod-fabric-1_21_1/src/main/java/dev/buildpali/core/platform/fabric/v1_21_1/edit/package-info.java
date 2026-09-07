/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.edit</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.edit.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link FabricBlockPlacer}</strong> - Fabric-specific block placer that handles tick-based block placement. Uses time budget per tick instead of fixed blocks per tick for adaptive performance.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setTickBudgetMs()</code>, <code>getTickBudgetMs()</code>, <code>cancel()</code>, <code>pause()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.edit;