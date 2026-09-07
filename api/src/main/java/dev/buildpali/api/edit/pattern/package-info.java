/**
 * Package <code>dev.buildpali.api.edit.pattern</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.edit.pattern.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link Pattern}</strong> - Represents a block-producing function used during world editing. A Pattern decides what block should be placed at a given position. It may use world state, r...
 *   </li>
 *   <li><strong>{@link PatternContext}</strong> - Provides contextual information required for evaluating a Pattern. A PatternContext is immutable and supplied for each pattern application. Patterns should u...
 *   </li>
 *   <li><strong>{@link PatternRegistry}</strong> - Registry for managing all Pattern implementations. This SPI is implemented by the Core module. It maintains a mapping between pattern identifiers and their c...
 *   </li>
 * </ul>
 */
package dev.buildpali.api.edit.pattern;