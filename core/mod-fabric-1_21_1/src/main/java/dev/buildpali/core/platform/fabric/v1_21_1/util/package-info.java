/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.util</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.util.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BlockUpdateSuppressor}</strong> - Global block update suppression controller. Used by BuildPali to prevent physics updates during multi-tick block placements.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>startSuppression()</code>, <code>endSuppression()</code>, <code>isSuppressionActive()</code>, <code>clearAllSuppressions()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RaycastHelper}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getHPosTarget()</code>, <code>raycastBlockOnly()</code>, <code>performHPos1()</code>, <code>performHPos2()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.util;