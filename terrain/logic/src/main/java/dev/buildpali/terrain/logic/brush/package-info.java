/**
 * Package <code>dev.buildpali.terrain.logic.brush</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.terrain.logic.brush.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ErodeBrush}</strong> - Erode 브러시 - 지형을 침식시킨다.  자연스러운 침식 효과를 시뮬레이션하여 지형을 깎아낸다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getDisplayName()</code>, <code>withTopBlock()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link LowerBrush}</strong> - Lower 브러시 - 지형을 낮춘다.  선택한 영역의 지형을 부드럽게 낮춘다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getDisplayName()</code>, <code>withTopBlock()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RaiseBrush}</strong> - Raise 브러시 - 지형을 높인다.  선택한 영역의 지형을 부드럽게 높인다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getDisplayName()</code>, <code>withFillBlock()</code>, <code>withTopBlock()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SmoothBrush}</strong> - Smooth 브러시 - 지형을 부드럽게 만든다.  주변 블록의 높이 평균을 계산하여 지형을 스무딩한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getDisplayName()</code>, <code>withFillBlock()</code>, <code>withTopBlock()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TerrainBrush}</strong> - Terrain 브러시 인터페이스.  지형 편집을 위한 브러시 동작을 정의한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getPosition()</code>, <code>getBlockId()</code>, <code>getType()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TerrainBrushAdapter}</strong> - Core SPI Brush 인터페이스를 구현하는 Terrain 브러시 래퍼.  TerrainBrush를 Core의 Brush SPI와 통합한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getName()</code>, <code>getDescription()</code>, <code>apply()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.terrain.logic.brush;