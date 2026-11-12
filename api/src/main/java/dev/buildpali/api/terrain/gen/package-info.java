/**
 * Package <code>dev.buildpali.api.terrain.gen</code>.
 *
 * <h2> Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2> Responsibilities</h2>
 * <p>특정 건축 테마에 구애받지 않는 범용 절차적 지형(Procedural Landscape) 생성 엔진을 제공합니다.
 * 연속 높이장(Heightfield), 프랙탈 노이즈 왜곡, 물리 조건 기반 표면 도색(Surface Painting) 규칙을 다룹니다.</p>
 *
 * <h2> Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link dev.buildpali.api.terrain.gen.HeightfieldSpec}</strong> - 수학적 높이장 명세 (Base height, amplitude, scale, octaves, terraceStep, warpStrength).
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>builder()</code>, <code>getBaseHeight()</code>, <code>getAmplitude()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link dev.buildpali.api.terrain.gen.GenerativeHeightmap}</strong> - 연속 고도 및 경사도 연산기.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getHeight(x, z)</code>, <code>getSlopeDegrees(x, z)</code>, <code>evaluateFlatness(cx, cz, r)</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link dev.buildpali.api.terrain.gen.StrataRule}</strong> - 복셀 조건 판정 인터페이스.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>matches(...)</code>, <code>getBlockId()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link dev.buildpali.api.terrain.gen.SimpleStrataRule}</strong> - 선언적 수치 기반 규칙 구현체.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>builder(blockId)</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link dev.buildpali.api.terrain.gen.SurfacePainter}</strong> - 규칙 우선순위에 따라 복셀 블록을 결정하는 도색기.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>paintBlock(...)</code>, <code>createDefaultNaturalPainter()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link dev.buildpali.api.terrain.gen.ProceduralTerrainGenerator}</strong> - 지형 및 수계 복셀 일괄/스트리밍 생성 오케스트레이터.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>generateRegion(...)</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.api.terrain.gen;
