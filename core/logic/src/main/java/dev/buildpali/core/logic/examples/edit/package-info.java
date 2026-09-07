/**
 * Package <code>dev.buildpali.core.logic.examples.edit</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.examples.edit.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AdvancedAsyncEditExample}</strong> - Examples demonstrating the advanced async edit features: - History integration (Undo/Redo) - Compression (Memory optimization) - Network progress (Client upd...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>batchQueue</code>, <code>progressTracker</code>, <code>metrics</code>, <code>persistentQueue</code></li>
 *       <li><strong>Key Methods:</strong> <code>exampleCompression()</code>, <code>exampleMetrics()</code>, <code>getStatus()</code>, <code>shutdown()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AsyncEditExample}</strong> - Example demonstrating how to use the async edit system. This shows the three main approaches: 1. Direct BatchQueue usage for fine control 2. AsyncEditSession...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>exampleMonitoring()</code>, <code>exampleCancellation()</code>, <code>exampleConfiguration()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.examples.edit;