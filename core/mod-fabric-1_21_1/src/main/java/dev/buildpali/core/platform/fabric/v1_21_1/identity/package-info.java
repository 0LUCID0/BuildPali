/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.identity</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.identity.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link FabricPlayer}</strong> - Fabric implementation of Player interface. Wraps Minecraft ServerPlayerEntity.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getMinecraftPlayer()</code>, <code>getUniqueId()</code>, <code>getName()</code>, <code>getPosition()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FabricPlayerMessenger}</strong> - Fabric implementation of PlayerMessenger. Sends messages to Minecraft players.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>sendMessage()</code>, <code>sendFormattedMessage()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.identity;