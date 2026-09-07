/**
 * Package <code>dev.buildpali.api.io</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.io.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link LightingAccess}</strong> - Provides platform-level access to lighting manipulation. This SPI abstracts all light-related operations so that the Core module can request relighting or di...
 *   </li>
 *   <li><strong>{@link WorldAccess}</strong> - Interface for accessing and modifying blocks in the world.
 *   </li>
 * </ul>
 */
package dev.buildpali.api.io;