/**
 * Package <code>dev.buildpali.ai.logic.synthesis.schema</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.synthesis.schema.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link DataSchema}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getVariables()</code>, <code>getDbTables()</code>, <code>getRegistryNamespace()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link LogicSchema}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getInitialState()</code>, <code>getStates()</code>, <code>getTransitions()</code>, <code>getTriggers()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ModSchema}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getRequiredMods()</code>, <code>getIsolationFallbacks()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SpatialSchema}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getWidth()</code>, <code>getHeight()</code>, <code>getLength()</code>, <code>getAnchorX()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SystemSchema}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getName()</code>, <code>getSpatial()</code>, <code>getLogic()</code>, <code>getData()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.synthesis.schema;