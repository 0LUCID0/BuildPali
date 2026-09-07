/**
 * Package <code>dev.buildpali.ai.logic.pipeline.artifacts</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.pipeline.artifacts.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BuildingFootprint}</strong> - 건물 모듈의 산출: 외곽 풋프린트 + 주재료/부재료/지붕재.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>x()</code>, <code>y()</code>, <code>z()</code>, <code>sizeX()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MaterialPalette}</strong> - 재료 팔레트(주재료, 부재료, 장식재). 모든 모듈이 자유롭게 참조 가능.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>primary()</code>, <code>secondary()</code>, <code>accents()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PlotLayout}</strong> - 부지 배치 모듈의 산출: 건물용 plot 직사각형 목록.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>x</code>, <code>y</code>, <code>z</code>, <code>sizeX</code></li>
 *       <li><strong>Key Methods:</strong> <code>plots()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RoadNetwork}</strong>
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>x</code>, <code>y</code>, <code>z</code>, <code>label</code></li>
 *       <li><strong>Key Methods:</strong> <code>nodes()</code>, <code>segments()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TerrainProfile}</strong> - 지형 정지 모듈이 산출하는 평탄화된 부지 프로파일.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>originX()</code>, <code>originY()</code>, <code>originZ()</code>, <code>sizeX()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.pipeline.artifacts;