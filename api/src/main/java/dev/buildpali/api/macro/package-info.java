/**
 * Package <code>dev.buildpali.api.macro</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.macro.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link MacroContext}</strong> - Context passed to macro execution. Provides access to: - The player who invoked the macro - The world in which it runs - The scheduler for async work - The c...
 *   </li>
 *   <li><strong>{@link MacroDefinition}</strong> - Immutable macro definition. A macro is identified by an ID and owned optionally by a player. It stores a human-readable name, a script body, and an optional ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getOwnerId()</code>, <code>getName()</code>, <code>getScriptBody()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MacroEngine}</strong> - SPI for macro execution and validation. Implementations define how macro scripts are interpreted (DSL interpreter, JS engine, function pipeline, etc.)
 *   </li>
 *   <li><strong>{@link MacroExecutionResult}</strong> - Immutable result of a macro execution.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>success()</code>, <code>errorMessage()</code>, <code>durationMillis()</code>, <code>producedMessages()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MacroStore}</strong> - Storage SPI for user-defined macros. Implementations may store macros in JSON, YAML, database, or platform-specific profile storage.
 *   </li>
 * </ul>
 */
package dev.buildpali.api.macro;