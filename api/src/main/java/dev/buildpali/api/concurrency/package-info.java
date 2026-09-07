/**
 * Package <code>dev.buildpali.api.concurrency</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.concurrency.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AsyncEditExecutor}</strong> - API-level contract for cancelling asynchronous edit operations. Core implementation should implement this and provide cancellation by source id.
 *   </li>
 *   <li><strong>{@link CancellationToken}</strong> - Token for cancelling an ongoing operation.
 *   </li>
 *   <li><strong>{@link Scheduler}</strong> - Scheduler for running tasks asynchronously or on the main thread.
 *   </li>
 * </ul>
 */
package dev.buildpali.api.concurrency;