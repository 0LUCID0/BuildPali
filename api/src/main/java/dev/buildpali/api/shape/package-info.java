/**
 * Package <code>dev.buildpali.api.shape</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.shape.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link Shape}</strong> - Represents a 3D shape that can generate block positions. Used by shape generation commands like sphere, cylinder, pyramid, etc.
 *   </li>
 *   <li><strong>{@link ShapeRegistry}</strong> - Registry for shape generators. Platform implementations provide shape generators for various geometric forms.
 *   </li>
 * </ul>
 */
package dev.buildpali.api.shape;