/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.io</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.io.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link FabricWorldAccess}</strong> - Minimal WorldAccess adapter for Fabric server worlds. Provides get/set using block resource IDs and preserves state properties where possible.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setBlock()</code>, <code>setBlockPacked()</code>, <code>getWorldName()</code>, <code>flush()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PlatformBlock}</strong> - Simple platform Block wrapper that carries a block id string and properties map into core logic. Extended to optionally carry BlockEntity NBT as a map.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>withProperty()</code>, <code>getNbt()</code>, <code>withNbt()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.io;