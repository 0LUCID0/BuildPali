/**
 * {{dev.buildpali.core.logic}}
 *
 * <h2>📦 Core Logic Module</h2>
 * <p><strong>Pure business logic (no Minecraft deps)</strong> | Java 8+ | Platform-agnostic core
 *
 * <h3>📁 Sub-packages</h3>
 * <ul>
 * <li><strong>brush/</strong> - Brush algorithms (terrain, pattern sampling, performance optimization)
 * <li><strong>clipboard/</strong> - Schematic storage & rotation transformations
 *   <ul>
 *   <li>schematic/ - Format parsing & block serialization
 *   </ul>
 * <li><strong>command/</strong> - Command parsing, registry, execution pipeline
 *   <ul>
 *   <li>impl/ - Internal command implementations
 *   </ul>
 * <li><strong>concurrency/</strong> - Thread pool, work queue, async task management
 * <li><strong>edit/</strong> - Block editing operations & transformations
 *   <ul>
 *   <li>operation/ - Individual edit operations (set, replace, mask)
 *   <li>pattern/ - Pattern parsing (e.g., "50%stone,40%dirt,10%gravel")
 *   <li>mask/ - Selection masking (raycast, regex shape)
 *   <li>remap/ - Block property remapping (rotation, variant changes)
 *   </ul>
 * <li><strong>examples/</strong> - Example command implementations for developers
 * <li><strong>expression/</strong> - Math expression evaluator (for commands like `/shape sphere [expr]`)
 * <li><strong>extension/</strong> - Plugin extension framework
 * <li><strong>history/</strong> - Undo/redo stack, transaction journaling
 * <li><strong>materials/</strong> - Material database (block properties, aliases, regex matching)
 * <li><strong>palette/</strong> - Color palette & dithering algorithms
 * <li><strong>permission/</strong> - Permission checking & caching
 * <li><strong>pos/</strong> - Position utilities (vector math, bounding boxes)
 * <li><strong>registry/</strong> - Material & shape registry management
 * <li><strong>schematic/</strong> - Schematic format handler (NBT, rotation, dimension scaling)
 * <li><strong>shape/</strong> - Parametric shape generation (sphere, cylinder, pyramid, torus)
 * <li><strong>util/</strong> - General utilities (collections, string parsing, math)
 * </ul>
 *
 * <h3>🎯 Purpose</h3>
 * <p>Implements all business logic for BuildPali operations: editing, transformation, analysis.
 * Never imports Minecraft classes — enables testing without Minecraft runtime.</p>
 *
 * <h3>⚙️ Key Classes</h3>
 * <ul>
 * <li><code>CommandParser</code> — Parse command strings into AST
 * <li><code>EditOperation</code> — Reversible world edit transaction
 * <li><code>Clipboard</code> — Schematic clipboard with rotation/transform
 * <li><code>BrushAlgorithm</code> — Brush stroke rendering
 * <li><code>Shape</code> — 3D shape generator (voxel iterator)
 * <li><code>MaterialDatabase</code> — Material lookup, property resolution
 * <li><code>HistoryManager</code> — Undo/redo transaction manager
 * </ul>
 *
 */
package dev.buildpali.core.logic;

