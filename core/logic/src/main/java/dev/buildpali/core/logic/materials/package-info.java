/**
 * Package <code>dev.buildpali.core.logic.materials</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.materials.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ClasspathLegacyMappingStore}</strong> - Loads legacy mappings from classpath resources under `legacy-mappings/`.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>loadLegacyMappings()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link LegacyIdMetaMapper}</strong> - Simple legacy id:meta -> canonical mapper template for older platforms (e.g., MC 1.7) This provides a small example mapping and demonstrates three failure po...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>createFromConfig()</code>, <code>mapLegacyToCanonical()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UnmappedLegacyCollector}</strong> - Collects unknown legacy mapping keys seen at runtime so server operators can review and add missing mappings incrementally.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>registerUnknown()</code>, <code>snapshotUnknown()</code>, <code>dumpToFile()</code>, <code>clear()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.materials;