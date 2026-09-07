/**
 * Package <code>dev.buildpali.api.command.model</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.command.model.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ArgumentSpec}</strong> - Specification for a command argument.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>name()</code>, <code>type()</code>, <code>required()</code>, <code>defaultValue()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandContext}</strong> - Context for command execution.
 *   </li>
 *   <li><strong>{@link CommandMeta}</strong> - Metadata for a command.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>name()</code>, <code>aliases()</code>, <code>description()</code>, <code>permission()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandRegistry}</strong> - Registry for command specifications.
 *   </li>
 *   <li><strong>{@link CommandSpec}</strong> - Specification for a command.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>meta()</code>, <code>arguments()</code>, <code>suggestionProviders()</code>, <code>getMeta()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SuggestionProvider}</strong> - Provider for command argument suggestions.
 *   </li>
 * </ul>
 */
package dev.buildpali.api.command.model;