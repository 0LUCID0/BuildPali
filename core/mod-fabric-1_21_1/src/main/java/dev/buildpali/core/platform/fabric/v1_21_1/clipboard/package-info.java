/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.clipboard</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.clipboard.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BlockStateTransformer}</strong> - Utility for transforming block states during rotation/flip operations. Handles facing, axis, rotation, and other directional properties.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>rotateBlockState()</code>, <code>flipBlockState()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ClipboardManager}</strong> - Memory-optimized clipboard manager with palette compression and disk swap. Features: - Palette compression: Block IDs stored as int indices instead of string...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setMaxBlocks()</code>, <code>setDiskThreshold()</code>, <code>setClipboard()</code>, <code>getClipboard()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.clipboard;