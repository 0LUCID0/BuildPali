/**
 * Package <code>dev.buildpali.core.logic.clipboard</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.clipboard.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BlockStateRegistry}</strong> - High-performance runtime registry for BlockState to int ID mapping.  This singleton provides bidirectional mapping between BlockState objects and compact int...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getInstance()</code>, <code>initSimple()</code>, <code>getId()</code>, <code>getState()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ClipboardImpl}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getBounds()</code>, <code>getOrigin()</code>, <code>withOrigin()</code>, <code>getMetadata()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ClipboardIOImpl}</strong> - Simple in-memory clipboard I/O implementation. This is a placeholder; actual file format support (Schematic, NBT, etc.) would be implemented as separate subc...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getFormatId()</code>, <code>getFileExtension()</code>, <code>write()</code>, <code>read()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ClipboardIORegistryImpl}</strong> - SPI implementation for ClipboardIO registry/factory. Manages multiple file format handlers (Schematic, NBT, etc.).
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>get()</code>, <code>getAvailableFormats()</code>, <code>findByExtension()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ClipboardStoreImpl}</strong> - SPI implementation of ClipboardStore. Manages in-memory clipboard storage and retrieval.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>save()</code>, <code>load()</code>, <code>exists()</code>, <code>delete()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CoreClipboardModule}</strong> - Main facade for the clipboard system in core:logic. Provides unified access to clipboard, storage, and I/O operations.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getInstance()</code>, <code>createClipboard()</code>, <code>createClipboardStore()</code>, <code>createClipboardIORegistry()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EntityClipboard}</strong> - Per-player entity clipboard — stores entity NBT snapshots captured during /bp clip copy -e and replays them on /bp clip paste.  Each entry is a EntityEntry c...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>typeId</code>, <code>relativePos</code>, <code>offsetZ</code>, <code>nbtData</code></li>
 *       <li><strong>Key Methods:</strong> <code>set()</code>, <code>get()</code>, <code>clear()</code>, <code>size()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PalettedBlockStorage}</strong> - Memory-efficient block storage using palette-based compression with bit packing.  This class implements a hybrid compression strategy:     Local Palette : Ma...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setBlock()</code>, <code>getBlock()</code>, <code>getPaletteSize()</code>, <code>getBitsPerBlock()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.clipboard;