/**
 * Package <code>dev.buildpali.core.logic.pos</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.pos.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link PackedPos}</strong> - Utilities to pack/unpack block positions into a single long (x,y,z). Layout: [x:26][z:26][y:12] = 64 bits X/Z are signed 26-bit (-2^25..2^25-1), Y is signed ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>pack()</code>, <code>unpackX()</code>, <code>unpackY()</code>, <code>unpackZ()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link Region}</strong> - Represents an axis-aligned bounding box (AABB) region. Immutable - all operations return new Region instances.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>of()</code>, <code>getMin()</code>, <code>getMax()</code>, <code>getMinX()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RegionOperation}</strong> - Operations for modifying regions (expand, contract, shift, inset, outset). All methods return new Region instances (immutable pattern).  Commands Supported  ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getDx()</code>, <code>getDy()</code>, <code>getDz()</code>, <code>opposite()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.pos;