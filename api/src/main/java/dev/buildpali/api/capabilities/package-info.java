/**
 * Package <code>dev.buildpali.api.capabilities</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.capabilities.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link CapabilityProvider}</strong> - SPI interface for querying editing capabilities of a given world.
 *   </li>
 *   <li><strong>{@link EditCapabilities}</strong> - Describes what kind of edit operations are supported for a given world. Platform implementations should return an immutable instance per-world (or per-dimens...
 *   </li>
 * </ul>
 */
package dev.buildpali.api.capabilities;