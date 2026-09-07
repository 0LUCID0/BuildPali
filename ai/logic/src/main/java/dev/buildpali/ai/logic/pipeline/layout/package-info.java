/**
 * Package <code>dev.buildpali.ai.logic.pipeline.layout</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.pipeline.layout.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link VoronoiLayoutGenerator}</strong> - VoronoiNoise를 활용하여 도로망 및 건물 부지 배치를 절차적으로 생성하는 발전기.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>generateRoadNetwork()</code>, <code>generatePlotLayout()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.pipeline.layout;