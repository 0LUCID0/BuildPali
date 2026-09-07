/**
 * Package <code>dev.buildpali.ai.platform.fabric.v1_21_1.command</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.platform.fabric.v1_21_1.command.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AiCommandExecutor}</strong> - Tracks the execution completion of AI commands. Allows waiting for a command to complete before executing the next one.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>markStarted()</code>, <code>markCompleted()</code>, <code>markFailed()</code>, <code>waitForCompletion()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiCommands}</strong> - /bp ai commands (chat + agent) with auto execution and history.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>sendJoinGuide()</code>, <code>getSelectionInfo()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ModuleCommands}</strong> - /bp ai module ... 와 /bp ai pipeline ... 명령을 등록한다.  기존 /bp ai agent 등은 그대로 유지되며, 본 어댑터는 ai/logic의 dev.buildpali.ai.logic.pipeline.BuildPipeline 오케스트레이터를 호출한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>attach()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.platform.fabric.v1_21_1.command;