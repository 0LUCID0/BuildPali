/**
 * Package <code>dev.buildpali.core.logic.registry</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.registry.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AbstractStringRegistry}</strong> - Base registry implementation for string-keyed registries. Provides common map handling and snapshot helpers.
 *   </li>
 *   <li><strong>{@link SimpleStringRegistry}</strong> - Simple concrete registry exposing public operations.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>unregister()</code>, <code>get()</code>, <code>getOptional()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.registry;