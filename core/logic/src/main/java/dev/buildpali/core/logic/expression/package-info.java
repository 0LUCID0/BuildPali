/**
 * Package <code>dev.buildpali.core.logic.expression</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.expression.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ExpressionParser}</strong> - Mathematical expression parser and evaluator for 3D generation. Supports variables (x, y, z) and common math functions.  Example expressions:     "y    "x^2 ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>evaluate()</code>, <code>evaluateBoolean()</code>, <code>validate()</code>, <code>getHelpText()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.expression;