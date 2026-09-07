/**
 * Package <code>dev.buildpali.ai.logic.execution</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.execution.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ParallelExecutor}</strong> - 병렬 요청 처리 및 부하 관리
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>taskId</code>, <code>buildStyle</code>, <code>userRequest</code>, <code>submittedTime</code></li>
 *       <li><strong>Key Methods:</strong> <code>getExecutionTime()</code>, <code>resizePool()</code>, <code>submitTask()</code>, <code>submitBatch()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.execution;