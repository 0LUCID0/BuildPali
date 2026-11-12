/**
 * Package <code>dev.buildpali.ai.logic.agent</code>.
 *
 * <h2> Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2> Responsibilities</h2>
 * <p>LLM이 하드코딩 없이 도구를 호출하며 주도적으로 건축을 완수하는 에이전틱 런타임 루프를 제공합니다.</p>
 *
 * <h2> Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link dev.buildpali.ai.logic.agent.ToolCallParser}</strong> - LLM 출력에서 JSON/도구 호출을 추출하는 파서.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>parseToolCalls(raw)</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link dev.buildpali.ai.logic.agent.ToolCallingAgentLoop}</strong> - 도구 실행 및 관찰 결과를 피드백하는 다중 턴 에이전트 루프.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>run(userGoal, ctx, maxTurns)</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.agent;
