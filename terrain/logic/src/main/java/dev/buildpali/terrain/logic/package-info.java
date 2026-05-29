/**
 * {{dev.buildpali.terrain.logic}}
 *
 * <h2>📦 Terrain Module (Terrain & Noise Generation)</h2>
 * <p><strong>Pure terrain generation logic (no Minecraft deps)</strong> | Java 8+ | Noise & brush layer
 *
 * <h3>📁 Sub-packages</h3>
 * <ul>
 * <li><strong>brush/</strong> - Terrain brushes (smooth, flatten, raise, sculpt)
 *   <ul>
 *   <li>Falloff curves (linear, smooth, bell)
 *   <li>Stencil patterns (radial, square, custom shapes)
 *   <li>Multi-layer blending
 *   </ul>
 * <li><strong>noise/</strong> - Noise generation (Perlin, Simplex, Worley, fractal Brownian motion)
 *   <ul>
 *   <li>Noise sampling & layering
 *   <li>Fractal octaves & persistence
 *   <li>Biome-specific noise configuration
 *   </ul>
 * </ul>
 *
 * <h3>🎯 Purpose</h3>
 * <p>Provides terrain generation algorithms for natural landscape creation:
 * - Procedural terrain from noise functions
 * - Interactive terrain sculpting brushes
 * - Erosion simulation & weathering
 * - Biome-specific terrain styling</p>
 *
 * <h3>⚙️ Key Classes</h3>
 * <ul>
 * <li><code>PerlinNoiseGenerator</code> — Perlin noise implementation
 * <li><code>SimplexNoiseGenerator</code> — Simplex noise (faster than Perlin)
 * <li><code>NoiseLayerer</code> — Combine multiple noise octaves
 * <li><code>TerrainBrush</code> — Interactive terrain brush (falloff + mask)
 * <li><code>ImprovedNoise</code> — Ken Perlin's improved noise algorithm
 * <li><code>BuildPaliTerrainExtension</code> — Module entry point
 * </ul>
 *
 */
package dev.buildpali.terrain.logic;

