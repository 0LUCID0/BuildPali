/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.concurrency</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.concurrency.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link FabricScheduler}</strong> - Fabric implementation of Scheduler. Bridges between thread pools and Minecraft's main thread.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>reset()</code>, <code>runAsync()</code>, <code>runSync()</code>, <code>runLater()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.concurrency;