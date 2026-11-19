/**
 * Package <code>dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers</code>.
 *
 *
 * <h2> Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2> Responsibilities</h2>
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.</p>
 *
 * <h2> Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AiAgentHandler}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>status()</code>, <code>approve()</code>, <code>chat()</code>, <code>agent()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiAnalysisHandler}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeAnalyzeTree()</code>, <code>getSelectionInfo()</code>, <code>getBlockType()</code>, <code>isAir()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiConfigHandler}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>help()</code>, <code>setUseLocal()</code>, <code>setModel()</code>, <code>setLocalModel()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiHistoryHandler}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>undo()</code>, <code>undoMultiple()</code>, <code>redo()</code>, <code>redoMultiple()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiMcpHandler}</strong> - /bp ai mcp ... command handler.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>attach()</code>, <code>executeStatus()</code>, <code>executeStart()</code>, <code>executeStop()</code>, <code>executeProposals()</code>, <code>executeApprove()</code>, <code>executeApply()</code>, <code>executeReject()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiPlanHandler}</strong> - /bp ai plan ... command handler.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>start()</code>, <code>refine()</code>, <code>finalize_()</code>, <code>large()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiStatusHandler}</strong> - /bp ai status 명령 핸들러. 모든 사용자 대상 텍스트는 lang 파일에 있는 i18n 키를 통해 전달한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeStatus()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiStrategyHandler}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeStrategyStatus()</code>, <code>executeStrategyWeights()</code>, <code>executeStrategyPreset()</code>, <code>executeStrategyReset()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;