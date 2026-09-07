/**
 * Package <code>dev.buildpali.core.logic.command</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.command.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link CoreCommandModule}</strong> - Main facade for the command system in core:logic. Provides unified access to CommandRegistry, parsing, and execution.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getInstance()</code>, <code>createArgTypeRegistry()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GenerateTreeCommand}</strong> - Lightweight stub for terrain generate tree command to satisfy platform modules during build. Real implementation may live elsewhere; this stub simply throws ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>execute()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SetBiomeCommand}</strong>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.command;