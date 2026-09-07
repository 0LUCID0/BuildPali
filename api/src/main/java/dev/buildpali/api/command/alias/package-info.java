/**
 * Package <code>dev.buildpali.api.command.alias</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.command.alias.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link CommandAliasDefinition}</strong> - Represents a single user-defined or built-in alias. Example: name = "rtw", expansion = "retexture red:wool white:concrete -seed random"
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getName()</code>, <code>getExpansion()</code>, <code>getDescription()</code>, <code>isUserDefined()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandAliasService}</strong> - Service responsible for: - Expanding user-defined aliases in a raw command line. - Per-player or global alias resolution. - Hot-reload of alias definitions f...
 *   </li>
 *   <li><strong>{@link CommandAliasStore}</strong> - SPI for loading/saving alias definitions.  A platform/core implementation will provide: - JSON-based alias storage - optional per-player or per-world profiles
 *   </li>
 * </ul>
 */
package dev.buildpali.api.command.alias;