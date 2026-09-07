/**
 * Package <code>dev.buildpali.api.world.biome</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.world.biome.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BiomeRef}</strong> - Immutable reference to a biome.  This interface is intentionally minimal. Implementations may internally wrap platform-native biome handles.
 *   </li>
 *   <li><strong>{@link BiomeView}</strong> - SPI for biome access on a per-block basis.  Platform implementations provide a view into the world’s biome storage. All operations must obey platform threadi...
 *   </li>
 * </ul>
 */
package dev.buildpali.api.world.biome;