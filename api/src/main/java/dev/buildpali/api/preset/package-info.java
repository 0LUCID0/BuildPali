/**
 * Package <code>dev.buildpali.api.preset</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.preset.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BrushPreset}</strong> - Value object representing a saved brush preset. A preset stores: - id: unique identifier (namespaced or user-scoped) - ownerId: optional player ID (null mean...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getOwnerId()</code>, <code>getBrushType()</code>, <code>getOptions()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandPreset}</strong> - Value object representing a stored command preset. A command preset stores: - id: unique identifier (namespaced or user-local) - ownerId: optional player ID ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getOwnerId()</code>, <code>getCommandLine()</code>, <code>getDescription()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PresetStore}</strong> - SPI for loading and saving presets (brush presets and command presets). Implementations may store presets in: - JSON files - database - platform-specific use...
 *   </li>
 * </ul>
 */
package dev.buildpali.api.preset;