/**
 * Package <code>dev.buildpali.api.edit.brush</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.edit.brush.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link Brush}</strong> - Represents a high-level brush tool that performs an editing action based on the given BrushContext. A Brush is stateless and fully reusable. Core and platfor...
 *   </li>
 *   <li><strong>{@link BrushContext}</strong> - Provides all contextual information required for executing a Brush. A BrushContext is immutable and represents a single execution frame. It exposes the invok...
 *   </li>
 *   <li><strong>{@link BrushRegistry}</strong> - Registry for managing all Brush implementations available to the system.  This interface is part of the API Service Provider Interfaces (SPI) and must be imp...
 *   </li>
 * </ul>
 */
package dev.buildpali.api.edit.brush;