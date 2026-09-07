/**
 * Package <code>dev.buildpali.core.logic.edit.pattern</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.edit.pattern.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BiomePattern}</strong> - A pattern that returns the typical surface block for the current biome.  Equivalent to FAWE's #biome pattern.  Because biome information requires world acces...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>bind()</code>, <code>unbind()</code>, <code>getId()</code>, <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ClipboardPattern}</strong> - A spatially-aware pattern that reads blocks from the player's active clipboard.  When a block is placed at world position P and the selection origin is O, th...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>unbind()</code>, <code>getId()</code>, <code>apply()</code>, <code>toString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link HandPattern}</strong> - A pattern that uses the block currently held in the player's main hand.  Equivalent to WorldEdit's #hand pattern.  Before running an edit that uses this patt...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>bind()</code>, <code>getHandBlock()</code>, <code>getId()</code>, <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link NoisePattern}</strong> - A pattern that selects between multiple inner patterns based on a Perlin-noise value at each block's position.  The noise value (normalized to [0, 1]) is use...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>apply()</code>, <code>toString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PatternParser}</strong> - Parser for WorldEdit-style pattern strings. Supported formats: - Single block: "stone" - Random pattern: "stone,dirt,grass_block" - Weighted pattern: "50%sto...
 *   </li>
 *   <li><strong>{@link PatternRegistryImpl}</strong> - Implementation of PatternRegistry.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>unregister()</code>, <code>get()</code>, <code>getAll()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RandomPattern}</strong> - Pattern that randomly selects from multiple blocks with equal probability. WorldEdit syntax: "stone,dirt,grass_block"
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>apply()</code>, <code>getBlocks()</code>, <code>size()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ScatterPattern}</strong> - A pattern that applies an inner pattern with a given probability per block.  Equivalent to FAWE's #scatter[density](pattern) pattern. Each block position ind...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>apply()</code>, <code>toString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SingleBlockPattern}</strong> - Simple single-block pattern implementation. Always returns the same block regardless of location.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>apply()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SurfaceLayerPattern}</strong> - A surface-layer pattern that places blocks only at the top-most non-air position in each XZ column — up to depth layers deep.  Equivalent to WorldEdit's % % ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>apply()</code>, <code>toString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link WeightedPattern}</strong> - Pattern that randomly selects from multiple blocks with weighted probabilities. WorldEdit syntax: "50%stone,30%dirt,20%grass_block"
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>apply()</code>, <code>getWeightedBlocks()</code>, <code>getTotalWeight()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.edit.pattern;