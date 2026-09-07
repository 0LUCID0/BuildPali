/**
 * Package <code>dev.buildpali.core.logic.clipboard.schematic</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.clipboard.schematic.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BlockEntityTransformer}</strong> - DEPRECATED: core wrapper removed. Use dev.buildpali.api.clipboard.schematic.BlockEntityTransformer instead. This class intentionally fails fast if referenced.
 *   </li>
 *   <li><strong>{@link SchematicFormat}</strong> - Sponge Schematic format constants and version information.  Based on the Sponge Schematic Specification v2 and v3.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>hasValidExtension()</code>, <code>ensureExtension()</code>, <code>getBlockIndex()</code>, <code>getCoordinates()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SchematicReader}</strong> - Reads Sponge Schematic format (.schem) files into clipboard data.  Supports Sponge Schematic Specification v1, v2, and v3.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getVersion()</code>, <code>getDataVersion()</code>, <code>getWidth()</code>, <code>getHeight()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SchematicWriter}</strong> - Writes Clipboard data to Sponge Schematic format (.schem) files.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setAuthor()</code>, <code>setName()</code>, <code>setDate()</code>, <code>save()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.clipboard.schematic;