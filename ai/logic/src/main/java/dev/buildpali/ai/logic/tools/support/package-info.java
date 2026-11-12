/**
 * Package <code>dev.buildpali.ai.logic.tools.support</code>.
 *
 * <h2> Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2> Responsibilities</h2>
 * <p>{@code AgentTool} 구현체들이 누적 실행 컨텍스트와 가상 복셀 월드를 조회·추론할 때 사용하는 공용 지원 유틸리티를 제공합니다.</p>
 *
 * <h2> Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BuildContextInspector}</strong> - 누적 빌드 명령을 가상 복셀 월드로 시뮬레이션하여 재질·경계를 추론하는 헬퍼.</li>
 * </ul>
 */
package dev.buildpali.ai.logic.tools.support;
