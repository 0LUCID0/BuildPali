/**
 * Package <code>dev.buildpali.api.edit.operation</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.edit.operation.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BatchConfig}</strong> - Configuration for batch processing behavior.
 *   </li>
 *   <li><strong>{@link BatchOperation}</strong> - Represents a batch of block changes that can be processed together for better performance in async world editing.
 *   </li>
 *   <li><strong>{@link BatchQueue}</strong> - Queue system for managing batch operations in async world editing. Handles prioritization, throttling, and cancellation of batch operations.
 *   </li>
 *   <li><strong>{@link Operation}</strong> - Represents a multistep world-editing operation. An Operation is a stateful, iterative task that performs block or biome modifications in small steps. This de...
 *   </li>
 *   <li><strong>{@link OperationContext}</strong> - Provides contextual information required for executing an Operation. An OperationContext is created per execution and is immutable except for progress report...
 *   </li>
 *   <li><strong>{@link OperationExecutor}</strong> - Executes an Operation asynchronously or synchronously depending on platform capabilities. This SPI abstraction allows Core to schedule multistep operations w...
 *   </li>
 *   <li><strong>{@link OperationProgressListener}</strong> - Listener for receiving progress updates from an executing Operation. This interface is used by OperationExecutor implementations to forward progress informat...
 *   </li>
 * </ul>
 */
package dev.buildpali.api.edit.operation;