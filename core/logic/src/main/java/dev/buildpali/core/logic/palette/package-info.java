/**
 * Package <code>dev.buildpali.core.logic.palette</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.palette.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link GlobalBlockPalette}</strong> - GlobalBlockPalette: Block   int id mapping. 블록 ID뿐만 아니라 속성(properties)까지 포함하여 저장한다. 이를 통해 히스토리 undo/redo 시 정확한 블록 상태를 복원할 수 있다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getOrCreateId()</code>, <code>getId()</code>, <code>getBlock()</code>, <code>getCanonical()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.palette;