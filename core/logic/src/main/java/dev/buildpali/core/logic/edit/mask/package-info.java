/**
 * Package <code>dev.buildpali.core.logic.edit.mask</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.edit.mask.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AllMask}</strong> - Mask that accepts all blocks.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>test()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BlockMask}</strong> - A mask that matches specific block types.  Examples:     stone - matches only stone   stone,dirt,grass_block - matches any of these blocks   minecraft:*_ore ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>test()</code>, <code>getAllowedBlocks()</code>, <code>fromString()</code>, <code>toString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BrightnessMask}</strong> - A mask that passes blocks whose light level (block light or sky light) falls within [minBrightness, maxBrightness].  Equivalent to FAWE's #brightness[min][ma...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>test()</code>, <code>toString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link Mask}</strong> - A mask determines which blocks should be affected by an operation.  Masks are used to filter block modifications based on position, block type, height, or ot...
 *   </li>
 *   <li><strong>{@link MaskParser}</strong> - Parser for mask expressions.  Syntax      Expression  Description     stone  Matches stone blocks     stone,dirt  Matches stone OR dirt     !air  Matches non...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>parse()</code>, <code>isValid()</code>, <code>getSyntaxHelp()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MaskRegistryImpl}</strong> - Implementation of MaskRegistry.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>unregister()</code>, <code>get()</code>, <code>getAll()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link Masks}</strong> - Collection of common mask implementations.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>intersection()</code>, <code>union()</code>, <code>negate()</code>, <code>heightRange()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link NoiseMask}</strong> - A mask that passes blocks based on a Perlin-noise value at their position.  Equivalent to WorldEdit/FAWE's #noise[scale][threshold] mask. A block passes if n...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>test()</code>, <code>toString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link OffsetMask}</strong> - A mask that tests the block at position + (dx, dy, dz) instead of the current position.  Equivalent to WorldEdit's #offset[dx,dy,dz]  mask. Example: #offset[...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>below()</code>, <code>above()</code>, <code>bindWorld()</code>, <code>isWorldBound()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PercentMask}</strong> - A mask that randomly passes blocks with a given probability.  Equivalent to FAWE's %  mask (percentage mask). Examples:     %50 — passes 50% of blocks   %25 ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>test()</code>, <code>toString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RegionMask}</strong> - A mask that passes only for blocks  inside  the player's current selection region (pos1/pos2 bounding box).  Equivalent to FAWE's #region mask.  Useful in co...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>test()</code>, <code>toString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SurfaceMask}</strong> - A mask that passes only for blocks that are  exposed to air  — i.e. at least one of the six cardinal neighbours is air (or missing).  This is the logic equiv...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>bindWorld()</code>, <code>isWorldBound()</code>, <code>test()</code>, <code>toString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link WorldAwareMask}</strong> - Extension of Mask that requires access to the surrounding world blocks to evaluate its condition.  World-aware masks (e.g.  #surface ,  #offset ) cannot be e...
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.edit.mask;