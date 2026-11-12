/**
 * Package <code>dev.buildpali.core.logic.object</code>.
 *
 *
 * <h2> Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2> Responsibilities</h2>
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.object.</p>
 *
 * <h2> Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link VoxelObjectBaker}</strong> - Translates a VoxelObject and its Transform3d into absolute world position block entries or {@code PackedBatchOperation} batches for queue submission.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>bakeToWorld()</code>, <code>bakeToPackedBatch()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VoxelObjectArchive} / {@link VoxelObjectArchiveCodec}</strong> - Binary TLV ({@code BPO1}) object-centric archive format with shared LZ4 voxel assets, metadata/thumbnail directory, and streaming batch baking.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>writeArchive()</code>, <code>readArchive()</code>, <code>readSummary()</code>, <code>bakeToPackedBatches()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VoxelObjectExtractor}</strong> - Extracts block entries from region bounds and creates a VoxelObject with calculated center pivot.
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.object;