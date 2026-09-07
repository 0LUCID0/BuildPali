/**
 * Package <code>dev.buildpali.api.clipboard</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.clipboard.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link Clipboard}</strong> - Represents a clipboard that stores blocks and entities.
 *   </li>
 *   <li><strong>{@link ClipboardBlockEntry}</strong> - Represents a block entry in a clipboard.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>position()</code>, <code>block()</code>, <code>entityData()</code>, <code>equals()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ClipboardBounds}</strong> - Represents the bounds of a clipboard.
 *   </li>
 *   <li><strong>{@link ClipboardData}</strong> - Represents clipboard data with metadata and the clipboard itself.
 *   </li>
 *   <li><strong>{@link ClipboardIO}</strong> - Service for reading and writing clipboard data.
 *   </li>
 *   <li><strong>{@link ClipboardMetadata}</strong> - Metadata for a clipboard.
 *   </li>
 *   <li><strong>{@link ClipboardStore}</strong> - Service for storing and retrieving clipboards.
 *   </li>
 *   <li><strong>{@link MutableClipboard}</strong> - Mutable clipboard used by I/O implementations when loading schematics.
 *   </li>
 * </ul>
 */
package dev.buildpali.api.clipboard;