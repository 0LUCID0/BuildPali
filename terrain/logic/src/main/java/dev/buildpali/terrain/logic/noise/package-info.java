/**
 * Package <code>dev.buildpali.terrain.logic.noise</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.terrain.logic.noise.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link NoiseGenerator}</strong> - 노이즈 생성기 인터페이스.  지형 생성에 사용되는 노이즈 함수를 정의한다.
 *   </li>
 *   <li><strong>{@link PerlinNoise}</strong> - Perlin 노이즈 생성기.  Ken Perlin이 개발한 클래식 노이즈 알고리즘 구현.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setSeed()</code>, <code>getSeed()</code>, <code>noise2D()</code>, <code>noise3D()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SimplexNoise}</strong> - Simplex 노이즈 생성기.  Ken Perlin이 2001년에 개발한 개선된 노이즈 알고리즘. Perlin 노이즈보다 적은 계산으로 더 자연스러운 결과를 생성한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setSeed()</code>, <code>getSeed()</code>, <code>noise2D()</code>, <code>noise3D()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VoronoiNoise}</strong> - Voronoi (Worley) 노이즈 생성기.  셀 기반 노이즈로, 세포 구조나 돌 표면 같은 패턴을 생성한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setSeed()</code>, <code>getSeed()</code>, <code>withDistanceType()</code>, <code>withReturnType()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.terrain.logic.noise;