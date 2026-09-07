/**
 * Package <code>dev.buildpali.core.logic.edit.remap</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.edit.remap.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link MaterialRemapper}</strong> - Smart material remapper for theme-based block substitution.  Enables instant theme changes like Oak → Spruce by intelligently remapping all related blocks (l...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>id</code>, <code>properties</code></li>
 *       <li><strong>Key Methods:</strong> <code>isRemapped()</code>, <code>getOriginalId()</code>, <code>getTargetId()</code>, <code>getPreservedProperties()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.edit.remap;