/**
 * Package <code>dev.buildpali.io.logic.schematic</code>.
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
 * <p>MCEdit's numeric-id {@code .schematic} mapped to today's blocks, read by the Fabric module's
 * {@code LegacySchematicIO}. The other formats (.schem, .litematic, core's .nbt) read through Minecraft's own NBT code
 * in the Fabric modules and are registered in {@code api.clipboard.ClipboardFormats}.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link LegacySchematicFormat}</strong> - MCEdit Legacy Schematic Format (.schematic) — read and write support.  This is the older WorldEdit/MCEdit format, used by Minecraft versions up to 1.12.2.  F...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>blocks</code>, <code>length</code></li>
 *       <li><strong>Key Methods:</strong> <code>hasValidExtension()</code>, <code>load()</code>, <code>save()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.io.logic.schematic;