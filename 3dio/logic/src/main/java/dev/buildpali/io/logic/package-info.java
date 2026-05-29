/**
 * {{dev.buildpali.io.logic}}
 *
 * <h2>📦 3D I/O Module (Schematic Handler)</h2>
 * <p><strong>Pure 3D file I/O logic (no Minecraft deps)</strong> | Java 8+ | Schematic format layer
 *
 * <h3>📁 Sub-packages</h3>
 * <ul>
 * <li><strong>schematic/</strong> - Schematic format parsing & serialization
 *   <ul>
 *   <li>NBT tag reading/writing
 *   <li>Block state palette compression
 *   <li>Dimension scaling & rotation
 *   <li>Legacy format compatibility (WorldEdit, MCEdit)
 *   </ul>
 * </ul>
 *
 * <h3>🎯 Purpose</h3>
 * <p>Handles all schematic file I/O operations:
 * - Save world selections to .schematic files
 * - Load & paste schematics with rotation/scale
 * - Convert between schematic formats
 * - Block state palette compression/decompression</p>
 *
 * <h3>⚙️ Key Classes</h3>
 * <ul>
 * <li><code>SchematicLoader</code> — Load .schematic files into memory
 * <li><code>SchematicSaver</code> — Save selections as .schematic
 * <li><code>BlockStatePalette</code> — Compress block data with dict encoding
 * <li><code>SchematicTransformer</code> — Rotate, scale, flip schematics
 * <li><code>BuildPali3dioExtension</code> — Module entry point
 * </ul>
 *
 */
package dev.buildpali.io.logic;

