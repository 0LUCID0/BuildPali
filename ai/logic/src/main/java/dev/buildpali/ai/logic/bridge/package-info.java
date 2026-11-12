/**
 * Package <code>dev.buildpali.ai.logic.bridge</code>.
 *
 * <h2> Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2> Responsibilities</h2>
 * <p>외부 클라이언트/에디터 WebSocket 브리지 요청을 구독하고 AI 분석 결과를 응답으로 송신하는 플랫폼 독립 브리지 계층입니다.</p>
 *
 * <h2> Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AiAuditBridgeHandler}</strong> - AI 감사 리포트 요청({@code BUILDPALI_AUDIT_REQ}) 구독 및 응답 핸들러.</li>
 * </ul>
 */
package dev.buildpali.ai.logic.bridge;
