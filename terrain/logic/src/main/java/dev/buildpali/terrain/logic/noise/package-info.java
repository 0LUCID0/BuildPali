/**
 * BuildPali Terrain 노이즈 생성기 패키지.
 *
 * <p>지형 생성에 사용되는 노이즈 알고리즘을 포함한다.</p>
 *
 * <h2>제공 노이즈 생성기</h2>
 * <ul>
 *   <li>{@link dev.buildpali.terrain.logic.noise.PerlinNoise} - 클래식 Perlin 노이즈</li>
 *   <li>{@link dev.buildpali.terrain.logic.noise.SimplexNoise} - 개선된 Simplex 노이즈</li>
 *   <li>{@link dev.buildpali.terrain.logic.noise.VoronoiNoise} - 셀 기반 Voronoi 노이즈</li>
 * </ul>
 *
 * <h2>사용 예시</h2>
 * <pre>{@code
 * NoiseGenerator noise = new SimplexNoise(12345);
 *
 * // 단순 노이즈
 * double value = noise.noise2D(x * 0.01, z * 0.01);
 *
 * // FBM (Fractal Brownian Motion) 노이즈
 * double fbmValue = noise.fbm2D(x * 0.01, z * 0.01,
 *     6,     // octaves
 *     0.5,   // persistence
 *     2.0    // lacunarity
 * );
 *
 * // 높이 계산 (0~128 범위)
 * int height = (int) ((fbmValue + 1) * 64);
 * }</pre>
 *
 * @since 0.2.0
 */
package dev.buildpali.terrain.logic.noise;

