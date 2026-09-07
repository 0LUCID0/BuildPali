/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link CurveCommandHandler}</strong> - Handles Catmull-Rom spline curve generation commands.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeCurveWaypoint()</code>, <code>executeCurveRun()</code>, <code>executeCurveClear()</code>, <code>executeCurveList()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GenExecutionHelper}</strong> - Helper for delegating procedural generation commands to ShapeCommand execution.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getCoords()</code>, <code>executeMaze()</code>, <code>executeHeightmap()</code>, <code>executeLayers()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MeshDeformCommandHandler}</strong> - Handles smooth falloff-weighted mesh deformation commands.
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;