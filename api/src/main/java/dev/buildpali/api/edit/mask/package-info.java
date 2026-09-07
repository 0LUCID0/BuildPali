/**
 * Package <code>dev.buildpali.api.edit.mask</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.edit.mask.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link Mask}</strong> - Represents a boolean condition used to determine whether a block position is eligible for editing. Masks are used by brushes, patterns, and operations to sel...
 *   </li>
 *   <li><strong>{@link MaskContext}</strong> - Provides contextual information required for evaluating a Mask.  A MaskContext is immutable and represents a single evaluation frame. The context exposes rea...
 *   </li>
 *   <li><strong>{@link MaskRegistry}</strong> - Registry for managing all Mask implementations. This interface is part of the public SPI and must be implemented by the Core module. It allows registering, u...
 *   </li>
 * </ul>
 */
package dev.buildpali.api.edit.mask;