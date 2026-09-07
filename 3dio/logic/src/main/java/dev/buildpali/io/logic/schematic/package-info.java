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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.io.logic.schematic.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link LegacySchematicFormat}</strong> - MCEdit Legacy Schematic Format (.schematic) — read and write support.  This is the older WorldEdit/MCEdit format, used by Minecraft versions up to 1.12.2.  F...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>blocks</code>, <code>length</code></li>
 *       <li><strong>Key Methods:</strong> <code>hasValidExtension()</code>, <code>load()</code>, <code>save()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link LitematicFormat}</strong> - Litematica Schematic Format (.litematic) — read and write support.  Litematica uses GZIP-compressed NBT with a bit-packed block storage inside each "region" ...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>blocks</code>, <code>depth</code></li>
 *       <li><strong>Key Methods:</strong> <code>hasValidExtension()</code>, <code>load()</code>, <code>save()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SchematicFormat}</strong> - Sponge Schematic Format (.schem) v2 구현. WorldEdit/FAWE 스케매틱과 호환됨.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>hasValidExtension()</code>, <code>ensureExtension()</code>, <code>getBlockIndex()</code>, <code>getCoordinates()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SchematicIOImpl}</strong> - Adapter implementing the SchematicIO SPI by delegating to the 3dio SchematicFormat implementation.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>save()</code>, <code>load()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SchematicManager}</strong> - 스케매틱 파일을 관리하는 매니저. 저장, 로드, 목록 조회, 삭제 기능을 제공.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>save()</code>, <code>load()</code>, <code>list()</code>, <code>delete()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link StructureFormat}</strong> - Minecraft NBT Structure Format (.nbt) — read and write support.  This is the format used by MC's built-in Structure Blocks and exported via /structure save. ...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>blocks</code></li>
 *       <li><strong>Key Methods:</strong> <code>hasValidExtension()</code>, <code>ensureExtension()</code>, <code>save()</code>, <code>load()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.io.logic.schematic;