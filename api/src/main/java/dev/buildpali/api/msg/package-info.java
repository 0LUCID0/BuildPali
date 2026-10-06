/**
 * Package <code>dev.buildpali.api.msg</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.msg.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link MessageCatalog}</strong> - Service Provider Interface for message template lookup. A MessageCatalog provides raw templates (not yet rendered). Example template: "Pasted {count} blocks ...
 *   </li>
 *   <li><strong>{@link InputException}</strong> - A refused player input (mask, pattern, expression, size) with a lang key and
 *     named values, shown in the player's language by the platform; getMessage() stays English for logs.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getKey()</code>, <code>getArgs()</code>, <code>withCause()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.api.msg;