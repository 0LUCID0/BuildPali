/**
 * Package <code>dev.buildpali.core.logic.edit</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.edit.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link CoreEditModule}</strong> - Main facade for the edit system in core:logic. Provides unified access to pattern, mask, brush, and operation registries.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getInstance()</code>, <code>createPatternRegistry()</code>, <code>createMaskRegistry()</code>, <code>createBrushRegistry()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FuzzySelector}</strong> - Flood-fill–based selection that expands from a seed position to all 6-connected blocks sharing the same block type.  Equivalent to WorldEdit's //sel fuzzy / ...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>positions</code>, <code>targetBlockId</code>, <code>limitHit</code></li>
 *       <li><strong>Key Methods:</strong> <code>boundingBox()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.edit;