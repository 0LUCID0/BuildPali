/**
 * Package <code>dev.buildpali.core.logic.command.impl</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.command.impl.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link CommandContextImpl}</strong> - Basic immutable CommandContext implementation.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getPlayer()</code>, <code>getArgument()</code>, <code>getArguments()</code>, <code>getRawCommand()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandHandlerExecutor}</strong> - Executes CommandHandlers with optional async support.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeSynchronous()</code>, <code>executeAsynchronous()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandRegistryImpl}</strong> - Implementation of CommandRegistry. Manages command registration and retrieval.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>unregister()</code>, <code>getCommand()</code>, <code>getHandler()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.command.impl;